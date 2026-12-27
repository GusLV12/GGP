package ggp.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ggp.inference.InferenceEngine;
import ggp.inference.InferenceLimitException;
import ggp.inference.Model;
import ggp.interpreter.Atom;
import ggp.interpreter.Interpreter;
import ggp.interpreter.Literal;
import ggp.interpreter.Program;
import ggp.interpreter.Rule;
import ggp.interpreter.Term;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Cálculo del modelo estándar (capítulo 4 del reporte): qué hechos se deducen de las reglas. */
class InferenceTest {

    /** Sección «Modelo estático» del juego de la resta: las cinco restas posibles y ninguna más. */
    @Test
    void derivesTheStaticModelOfSubtraction() throws Exception {
        Model model = engine(Descriptions.subtraction()).fixedModel();
        assertEquals(Set.of("(minus 1 1 0)", "(minus 2 1 1)", "(minus 3 1 2)", "(minus 2 2 0)", "(minus 3 2 1)"),
                facts(model, "minus"));
        assertEquals(Set.of("(role p1)", "(role p2)"), facts(model, "role"));
        assertEquals(Set.of("(init (pile 3))", "(init (control p1))"), facts(model, "init"));
        assertEquals(Set.of(), facts(model, "terminal"));
        assertEquals(Set.of(), facts(model, "legal"));
        // con un estado vacío nadie tiene el turno, así que las reglas dan «noop» a los dos
        assertEquals(Set.of("(legal p1 noop)", "(legal p2 noop)"),
                facts(engine(Descriptions.subtraction()).inferState(List.of()), "legal"));
    }

    /** Secciones «Legalidad» y «Transición» de la resta, desde el estado inicial. */
    @Test
    void derivesLegalMovesAndSuccessorOfSubtraction() throws Exception {
        InferenceEngine engine = engine(Descriptions.subtraction());
        String state = "(true (pile 3)) (true (control p1))";
        assertEquals(Set.of("(legal p1 (take 1))", "(legal p1 (take 2))", "(legal p2 noop)"),
                facts(infer(engine, atoms(state)), "legal"));
        assertEquals(Set.of("(next (pile 1))", "(next (control p2))"),
                facts(infer(engine, atoms(state + "(does p1 (take 2)) (does p2 noop)")), "next"));
    }

    /** Tabla «Evaluación de las reglas de transición del Gato»: 1 hecho nuevo, 8 que se conservan y el turno. */
    @Test
    void derivesTheFirstTransitionOfTicTacToe() throws Exception {
        InferenceEngine engine = engine(Descriptions.ticTacToe());
        String state = board("bbb bbb bbb", "x");
        Model model = infer(engine, atoms(state));
        assertEquals(10, facts(model, "legal").size());
        assertTrue(facts(model, "legal").contains("(legal o noop)"));
        assertEquals(29, facts(model, "base").size());
        assertEquals(20, facts(model, "input").size());

        Set<String> next = facts(infer(engine, atoms(state + "(does x (mark 2 2)) (does o noop)")), "next");
        assertEquals(facts(board("bbb bxb bbb", "o").replace("(true ", "(next ")), next);
    }

    /** Estados terminales que resuelve el reporte: la diagonal de «x» y el tablero lleno sin líneas. */
    @Test
    void derivesTheFinalStatesOfTicTacToe() throws Exception {
        InferenceEngine engine = engine(Descriptions.ticTacToe());
        Model victory = infer(engine, atoms(board("xob bxo bbx", "o")));
        assertEquals(Set.of("(line x)"), facts(victory, "line"));
        assertEquals(Set.of("open"), facts(victory, "open"));
        assertEquals(Set.of(), facts(victory, "board_full"));
        assertEquals(Set.of("terminal"), facts(victory, "terminal"));
        assertEquals(Set.of("(goal x 100)", "(goal o 0)"), facts(victory, "goal"));

        Model draw = infer(engine, atoms(board("xox xoo oxx", "o")));
        assertEquals(Set.of(), facts(draw, "line"));
        assertEquals(Set.of(), facts(draw, "open"));
        assertEquals(Set.of("board_full"), facts(draw, "board_full"));
        assertEquals(Set.of("(goal x 50)", "(goal o 50)"), facts(draw, "goal"));
    }

    /** Las condiciones se comprueban aunque la regla las escriba antes de dar valor a sus variables. */
    @Test
    void acceptsConditionsInAnyOrder() throws Exception {
        assertEquals(Set.of("(p b)"), derived("p", """
                (q a) (q b) (q c) (r a)
                (<= (p ?x) (not (r ?x)) (distinct ?x c) (q ?x))"""));
        assertEquals(Set.of("(p (f a))"), derived("p", """
                (q (f a)) (q (g a)) (q a) (r (f a))
                (<= (p (f ?x)) (r (f ?x)) (q (f ?x)))"""));
        // un hecho de entrada con otra forma no cumple la condición, pero tampoco interrumpe el cálculo
        assertEquals(Set.of("(p a)"), facts(
                infer(engine("(<= (p ?x) (true (f ?x b)))"), atoms("(true (f a)) (true (f a b)) (true a)")), "p"));
        // una variable repetida debe tomar siempre el mismo valor
        assertEquals(Set.of("(p a)"), derived("p", "(q a a) (q a b) (<= (p ?x) (q ?x ?x))"));
    }

    /** Recursión: los caminos de un grafo son los que da el algoritmo de Warshall. */
    @Test
    void derivesRecursiveRelations() throws Exception {
        Random random = new Random(7);
        for (int round = 0; round < 200; round++) {
            int size = 2 + random.nextInt(6);
            boolean[][] path = new boolean[size][size];
            StringBuilder text = new StringBuilder("(<= (path ?a ?b) (edge ?a ?b))\n"
                    + "(<= (path ?a ?c) (path ?a ?b) (edge ?b ?c))\n(edge n0 n1)\n");
            path[0][1] = true;
            for (int edge = random.nextInt(2 * size); edge > 0; edge--) {
                int from = random.nextInt(size);
                int to = random.nextInt(size);
                path[from][to] = true;
                text.append("(edge n").append(from).append(" n").append(to).append(")\n");
            }
            for (int middle = 0; middle < size; middle++) {
                for (int from = 0; from < size; from++) {
                    for (int to = 0; to < size; to++) {
                        path[from][to] |= path[from][middle] && path[middle][to];
                    }
                }
            }
            Set<String> expected = new TreeSet<>();
            for (int from = 0; from < size; from++) {
                for (int to = 0; to < size; to++) {
                    if (path[from][to]) {
                        expected.add("(path n" + from + " n" + to + ")");
                    }
                }
            }
            assertEquals(expected, derived("path", text.toString()), text::toString);
        }
    }

    /**
     * Programas al azar contra la definición: se escriben todas las instancias sin variables de cada regla y
     * se aplican por estratos hasta que no sale nada nuevo.
     */
    @Test
    void matchesTheDefinitionOnRandomPrograms() throws Exception {
        Random random = new Random(11);
        int derived = 0;
        for (int round = 0; round < 3_000; round++) {
            String text = randomProgram(random);
            Program program = Validation.validate(text);
            List<Atom> input = atoms("(true a) (true (f b)) (does a b)");
            Set<String> expected = modelByDefinition(program, input);
            assertEquals(expected, allFacts(program, infer(new InferenceEngine(program), input)), () -> text);

            // el significado no depende del orden en que estén escritas las reglas
            List<Rule> shuffled = new ArrayList<>(program.rules());
            Collections.shuffle(shuffled, random);
            Program reordered = new Program(shuffled, program.signature(), program.strata());
            assertEquals(expected, allFacts(program, infer(new InferenceEngine(reordered), input)), () -> text);
            derived += expected.size();
        }
        assertTrue(derived > 20_000, derived + " hechos");
    }

    /** Una recursión larga no debe volver a revisar en cada ronda lo que ya se había deducido. */
    @Test
    void derivesLongRecursionsQuickly() throws Exception {
        int length = 300;
        StringBuilder text = new StringBuilder("(<= (path ?a ?b) (edge ?a ?b))\n"
                + "(<= (path ?a ?c) (path ?a ?b) (edge ?b ?c))\n");
        for (int node = 0; node < length; node++) {
            text.append("(edge n").append(node).append(" n").append(node + 1).append(")\n");
        }
        InferenceEngine engine = engine(text.toString());
        assertTimeoutPreemptively(Duration.ofSeconds(20), () ->
                assertEquals(length * (length + 1) / 2, engine.inferState(List.of()).factsOf("path").size()));
    }

    /** Una regla puede generar más hechos de los que caben en memoria; se detiene con un aviso. */
    @Test
    void stopsWhenARuleDerivesTooManyFacts() throws Exception {
        String digits = "(d 0) (d 1) (d 2) (d 3) (d 4) (d 5) (d 6) (d 7) (d 8) (d 9)\n";
        String rule = "(<= (p ?a ?b ?c ?d ?e ?f ?g ?h) (d ?a) (d ?b) (d ?c) (d ?d) (d ?e) (d ?f) (d ?g) (d ?h)";
        InferenceEngine large = engine(digits + rule + " (true on))");
        assertTimeoutPreemptively(Duration.ofSeconds(20),
                () -> assertThrows(InferenceLimitException.class, () -> infer(large, atoms("(true on)"))));
        // cuenta también lo que ya se había deducido: 600 000 hechos fijos y 600 000 del estado
        InferenceEngine split = engine(digits + "(<= (e ?a) (d ?a) (distinct ?a 0) (distinct ?a 1) (distinct ?a 2)"
                + " (distinct ?a 3)) (<= (p ?a ?b ?c ?d ?f ?g) (d ?a) (d ?b) (d ?c) (d ?d) (d ?f) (e ?g))"
                + " (<= (q ?a ?b ?c ?d ?f ?g) (p ?a ?b ?c ?d ?f ?g) (true on))");
        assertThrows(InferenceLimitException.class, () -> infer(split, atoms("(true on)")));
        // si no depende del estado, el aviso aparece al preparar las reglas
        assertThrows(InferenceLimitException.class, () -> engine(digits + rule + ")"));
        InferenceEngine small = engine(digits + "(<= (p ?a ?b ?c ?d) (d ?a) (d ?b) (d ?c) (d ?d))");
        assertEquals(10_000, small.fixedModel().factsOf("p").size());
    }

    /** Cada condición y cada nivel de un término ocupan la pila de llamadas; se avisa antes de agotarla. */
    @Test
    void stopsBeforeExhaustingTheCallStack() throws Exception {
        String conditions = " (q ?x)".repeat(999);
        assertEquals(1, derived("p", "(q a) (<= (p ?x) (q ?x)" + conditions + ")").size());
        InferenceLimitException tooMany = assertThrows(InferenceLimitException.class,
                () -> engine("(q a)\n(<= (p ?x) (q ?x) (q ?x)" + conditions + ")"));
        assertEquals("La regla de la línea 2 tiene más de 1000 condiciones", tooMany.getMessage());

        // el contador del capítulo 4: válido, pero crece en cada turno; aquí, con la regla más larga posible
        InferenceEngine counter = engine("(q a) (<= (next (s ?n)) (true ?n)" + " (q a)".repeat(999) + ")");
        List<Atom> state = atoms("(true 0)");
        for (int turn = 1; turn <= 999; turn++) {
            Atom next = infer(counter, state).factsOf("next").iterator().next();
            state = List.of(new Atom(state.getFirst().name(), next.arguments()));
        }
        List<Atom> deepest = List.of(new Atom(state.getFirst().name(),
                infer(counter, state).factsOf("next").iterator().next().arguments()));
        assertThrows(InferenceLimitException.class, () -> infer(counter, deepest));
    }

    /** Las jugadas se agregan sobre el modelo del estado sin cambiarlo; así se prueban varias desde el mismo. */
    @Test
    void keepsTheStateModelUnchanged() throws Exception {
        InferenceEngine engine = engine("""
                (q a) (<= (always ?x) (q ?x)) (<= (now ?x) (true ?x))
                (<= (next ?x) (now ?x) (not (does r ?x))) (<= (next (moved ?x)) (does r ?x))""");
        Model state = engine.inferState(List.of(term("a"), term("b")));
        Term role = term("r");
        for (String action : List.of("a", "b", "a")) {
            String other = action.equals("a") ? "b" : "a";
            assertEquals(Set.of("(next " + other + ")", "(next (moved " + action + "))"),
                    facts(engine.inferMoves(state, Map.of(role, term(action))), "next"));
        }
        assertEquals(Set.of(), facts(state, "next"));
        assertEquals(Set.of("(now a)", "(now b)"), facts(state, "now"));
        assertEquals(Set.of(), facts(engine.fixedModel(), "now"));
        assertEquals(Set.of("(always a)"), facts(engine.fixedModel(), "always"));
        assertThrows(UnsupportedOperationException.class, () -> engine.fixedModel().factsOf("q").clear());
    }

    /** Hechos de una relación que se deducen sin conocer ningún estado. */
    private static Set<String> derived(String relation, String text) throws Exception {
        return facts(engine(text).fixedModel(), relation);
    }

    /** Separa los hechos «true» y «does» y calcula con ellos el modelo completo. */
    private static Model infer(InferenceEngine engine, List<Atom> input) {
        List<Term> fluents = new ArrayList<>();
        Map<Term, Term> actions = new LinkedHashMap<>();
        for (Atom fact : input) {
            if (fact.name().text().equals("true")) {
                fluents.add(fact.arguments().getFirst());
            } else {
                actions.put(fact.arguments().getFirst(), fact.arguments().getLast());
            }
        }
        return engine.inferMoves(engine.inferState(fluents), actions);
    }

    private static InferenceEngine engine(String text) throws Exception {
        return new InferenceEngine(Validation.validate(text));
    }

    /** Lee hechos escritos en GDL, incluidos los de «true» y «does», que una descripción no puede declarar. */
    private static List<Atom> atoms(String text) throws Exception {
        return Interpreter.parse(Interpreter.tokenize(text)).stream().map(Rule::head).toList();
    }

    private static Set<String> facts(Model model, String relation) {
        return strings(model.factsOf(relation));
    }

    private static Set<String> facts(String text) throws Exception {
        return strings(atoms(text));
    }

    private static Set<String> strings(Collection<Atom> atoms) {
        return atoms.stream().map(Atom::toString).collect(Collectors.toCollection(TreeSet::new));
    }

    private static Set<String> allFacts(Program program, Model model) {
        Set<String> all = new TreeSet<>();
        Set<String> relations = new HashSet<>(program.strata().keySet());
        relations.addAll(List.of("true", "does")); // la entrada también forma parte del modelo
        relations.forEach(relation -> all.addAll(facts(model, relation)));
        return all;
    }

    /** Estado del Gato a partir de sus tres filas y el turno. */
    private static String board(String rows, String turn) {
        StringBuilder text = new StringBuilder("(true (control " + turn + "))");
        String marks = rows.replace(" ", "");
        for (int cell = 0; cell < marks.length(); cell++) {
            text.append("(true (cell ").append(cell / 3 + 1).append(' ').append(cell % 3 + 1).append(' ')
                    .append(marks.charAt(cell)).append("))");
        }
        return text.toString();
    }

    /** Cada regla consulta relaciones anteriores o, sin negarla, la suya; así siempre es estratificada. */
    private static String randomProgram(Random random) {
        String[] values = {"a", "b", "?x", "?y", "?x", "?y", "(f ?x)", "(f b)"};
        StringBuilder text = new StringBuilder("(p0 a b) (p0 b (f a)) (p0 a a)\n");
        for (int rule = 2 + random.nextInt(6); rule > 0; rule--) {
            int head = 1 + random.nextInt(3);
            text.append("(<= (p").append(head).append(" ?x ").append(random.nextBoolean() ? "?y" : "a").append(')');
            List<String> body = new ArrayList<>(List.of("(p0 ?x ?y)"));
            if (random.nextInt(3) == 0) {
                body.set(0, "(true ?x) (p0 ?y ?z)");
            }
            for (int literal = random.nextInt(3); literal > 0; literal--) {
                boolean negated = random.nextInt(3) == 0;
                String atom = "(p" + random.nextInt(head) + " " + values[random.nextInt(values.length)] + " "
                        + values[random.nextInt(values.length)] + ")";
                body.add(negated ? "(not " + atom + ")" : atom);
            }
            switch (random.nextInt(5)) {
                case 0 -> body.add("(p" + head + " ?y ?x)");
                case 1 -> body.add("(distinct ?x ?y)");
                case 2 -> body.add("(does ?x ?y)");
                default -> { }
            }
            Collections.shuffle(body, random);
            text.append(' ').append(String.join(" ", body)).append(")\n");
        }
        return text.toString();
    }

    private static Set<String> modelByDefinition(Program program, List<Atom> input) throws Exception {
        List<Term> universe = List.of(term("a"), term("b"), term("(f a)"), term("(f b)"));
        Set<String> model = new HashSet<>(strings(input));
        int highest = Collections.max(program.strata().values());
        for (int stratum = 0; stratum <= highest; stratum++) {
            List<Rule> instances = new ArrayList<>();
            for (Rule rule : program.rules()) {
                if (program.strata().get(rule.head().name().text()) == stratum) {
                    for (Term x : universe) {
                        for (Term y : universe) {
                            for (Term z : rule.toString().contains("?z") ? universe : universe.subList(0, 1)) {
                                instances.add(ground(rule, Map.of("?x", x, "?y", y, "?z", z)));
                            }
                        }
                    }
                }
            }
            boolean changed = true;
            while (changed) {
                changed = false;
                for (Rule rule : instances) {
                    if (rule.body().stream().allMatch(literal -> holds(literal, model))) {
                        changed |= model.add(rule.head().toString());
                    }
                }
            }
        }
        return new TreeSet<>(model);
    }

    private static boolean holds(Literal literal, Set<String> model) {
        return switch (literal) {
            case Literal.Positive positive -> model.contains(positive.atom().toString());
            case Literal.Negative negative -> !model.contains(negative.atom().toString());
            case Literal.Distinct distinct -> !distinct.left().toString().equals(distinct.right().toString());
            case Literal.Disjunction disjunction -> throw new AssertionError(disjunction);
        };
    }

    /** Sustituye las variables en el texto de la regla y la vuelve a leer. */
    private static Rule ground(Rule rule, Map<String, Term> values) throws Exception {
        String text = rule.toString();
        for (Map.Entry<String, Term> value : values.entrySet()) {
            text = text.replace(value.getKey(), value.getValue().toString());
        }
        return Interpreter.parse(Interpreter.tokenize(text)).getFirst();
    }

    private static Term term(String text) throws Exception {
        return atoms("(t " + text + ")").getFirst().arguments().getFirst();
    }
}
