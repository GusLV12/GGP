package ggp.project;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ggp.interpreter.Diagnostic;
import ggp.interpreter.Interpreter;
import ggp.interpreter.InvalidDescriptionException;
import ggp.interpreter.Program;
import ggp.interpreter.Signature;
import ggp.interpreter.Token;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** RA-03 y RA-04: signatura consistente, palabras reservadas y palabras de otros dialectos. */
class SignatureTest {
    /** Aridades de las ecuaciones de K_Γ y K_dom del capítulo 4. */
    private static final Map<String, Integer> RESERVED = Map.of("role", 1, "init", 1, "true", 1, "does", 2,
            "legal", 2, "next", 1, "terminal", 0, "goal", 2, "base", 1, "input", 2);
    private static final Set<String> CONNECTIVES = Set.of("<=", "not", "or", "distinct");
    private static final Set<String> OTHER_DIALECTS = Set.of("sees", "random", "knows");

    /** Los dos fragmentos de la tabla de descripciones defectuosas que violan RA-03 y RA-04. */
    @Test
    void rejectsTheDefectiveDescriptionsOfTheReport() {
        assertEquals(List.of("1:13 «cell» se usa aquí con 3 argumentos y en la línea 1 con 2 argumentos"),
                errors("(cell 1 1) (cell 1 1 b)"));
        assertEquals(List.of("1:2 «sees» pertenece a otro dialecto de GDL y no se admite"),
                errors("(sees x (cell 1 1 o))"));
    }

    @Test
    void findsTheTicTacToeSignatureOfTheReport() throws Exception {
        Signature signature = validate(Descriptions.ticTacToe()).signature();
        assertEquals(Set.of("x", "o", "b", "1", "2", "3", "noop", "0", "50", "100"), signature.constants());
        assertEquals(Map.of("cell", 3, "control", 1, "mark", 2), signature.functions());
        Map<String, Integer> relations = new HashMap<>(RESERVED);
        relations.putAll(Map.of("line", 1, "open", 0, "board_full", 0, "index", 1, "filler", 1));
        assertEquals(relations, signature.relations());
    }

    @Test
    void acceptsTheOtherGames() throws Exception {
        for (String text : List.of(Descriptions.subtraction(), Descriptions.rastro())) {
            assertDoesNotThrow(() -> validate(text));
        }
    }

    @Test
    void rejectsOtherDialectsWhereverTheyAppear() {
        assertEquals(List.of("1:7 «random» pertenece a otro dialecto de GDL y no se admite"),
                errors("(role random)"));
        assertEquals(List.of("1:8 «knows» pertenece a otro dialecto de GDL y no se admite"),
                errors("(<= p (knows x q))"));
    }

    @Test
    void rejectsReservedWordsUsedInAnotherWay() {
        assertEquals(List.of("1:7 «legal» es una palabra reservada y no puede usarse como constante"),
                errors("(role legal)"));
        assertEquals(List.of("1:8 «does» es una palabra reservada y no puede usarse como función"),
                errors("(init (does x a))"));
        assertEquals(List.of("1:2 «goal» lleva 2 argumentos y aquí tiene 1 argumento"), errors("(goal x)"));
        assertEquals(List.of("1:2 «terminal» no lleva argumentos y aquí tiene 1 argumento"), errors("(terminal x)"));
        assertEquals(List.of("1:5 «legal» lleva 2 argumentos y aquí no tiene argumentos"), errors("(<= legal p)"));
    }

    @Test
    void rejectsANameWithTwoRoles() {
        assertEquals(List.of("2:2 «x» se usa aquí como relación y en la línea 1 como constante"),
                errors("(role x)\n(x a)"));
        assertEquals(List.of("1:11 «f» se usa aquí como función y en la línea 1 como relación"),
                errors("(f a) (g (f a))"));
    }

    /** Se informan todos los errores, en el orden del archivo, y cada uso equivocado una sola vez. */
    @Test
    void reportsEveryErrorOnce() {
        assertEquals(List.of("1:7 «random» pertenece a otro dialecto de GDL y no se admite",
                "2:2 «goal» lleva 2 argumentos y aquí tiene 1 argumento",
                "4:2 «p» se usa aquí con 2 argumentos y en la línea 3 con 1 argumento"),
                errors("(role random)\n(goal random)\n(p a)\n(p a b)\n(p b a)"));
    }

    @Test
    void checksEveryKindOfLiteral() {
        assertEquals(List.of("1:12 «goal» lleva 2 argumentos y aquí tiene 1 argumento",
                "1:26 «sees» pertenece a otro dialecto de GDL y no se admite",
                "1:50 «role» es una palabra reservada y no puede usarse como constante"),
                errors("(<= p (or (goal x) (not (sees a b))) (distinct a role))"));
        assertEquals(List.of("1:17 «role» es una palabra reservada y no puede usarse como constante"),
                errors("(<= p (distinct role a))"));
    }

    /** También van en orden los errores que encuentran comprobaciones distintas. */
    @Test
    void sortsErrorsFromDifferentChecks() {
        assertEquals(List.of("1:5 Los «or» de esta regla dan más de 1000 combinaciones",
                "2:2 «goal» lleva 2 argumentos y aquí tiene 1 argumento"),
                errors("(<= p" + " (or a b)".repeat(10) + ")\n(goal x)"));
    }

    /** Cambia nombres y argumentos del Gato al azar y compara con las condiciones escritas como conjuntos. */
    @Test
    void matchesTheDefinitionForAlteredTicTacToe() throws Exception {
        List<String> original = Interpreter.tokenize(Descriptions.ticTacToe()).stream().map(Token::text).toList();
        List<String> names = List.of("cell", "mark", "x", "1", "role", "true", "goal", "terminal", "line", "open",
                "sees", "random", "nuevo");
        Random random = new Random(2027);
        int accepted = 0;
        int rejected = 0;
        for (int round = 0; round < 5_000; round++) {
            String[] tokens = original.toArray(String[]::new);
            int index = random.nextInt(tokens.length);
            if (Set.of("(", ")").contains(tokens[index]) || CONNECTIVES.contains(tokens[index])) {
                continue;
            }
            tokens[index] = switch (random.nextInt(3)) {
                case 0 -> tokens[index] + " " + tokens[index];
                case 1 -> tokens[index].startsWith("?") ? "?nueva" : "nuevo";
                default -> tokens[index].startsWith("?") ? "x" : names.get(random.nextInt(names.size()));
            };
            String text = String.join(" ", tokens);
            if (!isGrammatical(text)) { // por ejemplo, un «not» con dos átomos
                continue;
            }
            boolean expected = isConsistent(text);
            // los errores que nombran una variable son de seguridad, no de la signatura
            boolean actual = errorsOrEmpty(text).stream().allMatch(d -> d.message().startsWith("«?"));
            assertEquals(expected, actual, () -> text);
            accepted += expected ? 1 : 0;
            rejected += expected ? 0 : 1;
        }
        assertTrue(accepted > 200 && rejected > 1_000, accepted + " aceptadas y " + rejected + " rechazadas");
    }

    /**
     * Definición de consistencia del capítulo 4, sin usar el árbol: basta la profundidad de cada nombre dentro
     * de su átomo y contar los elementos de su lista.
     */
    private static boolean isConsistent(String text) {
        Set<String> constants = new HashSet<>();
        Map<String, Set<Integer>> functions = new HashMap<>();
        Map<String, Set<Integer>> relations = new HashMap<>();
        Deque<String[]> lists = new ArrayDeque<>(); // nombre, clase y número de elementos de cada lista abierta
        String previous = "";
        for (String token : text.split(" ")) {
            boolean inTerm = !lists.isEmpty() && !lists.peek()[1].equals("connective") || !lists.isEmpty()
                    && lists.peek()[0].equals("distinct");
            if (token.equals("(")) {
                countElement(lists);
                lists.push(new String[] {"", inTerm ? "function" : "relation", "0"});
            } else if (token.equals(")")) {
                String[] list = lists.pop();
                if (!list[1].equals("connective")) {
                    (list[1].equals("function") ? functions : relations)
                            .computeIfAbsent(list[0], key -> new HashSet<>()).add(Integer.valueOf(list[2]));
                }
            } else if (previous.equals("(")) {
                lists.peek()[0] = token;
                lists.peek()[1] = CONNECTIVES.contains(token) ? "connective" : lists.peek()[1];
            } else {
                countElement(lists);
                if (!inTerm) {
                    relations.computeIfAbsent(token, key -> new HashSet<>()).add(0);
                } else if (!token.startsWith("?")) {
                    constants.add(token);
                }
            }
            previous = token;
        }
        Set<String> all = new HashSet<>(constants);
        all.addAll(functions.keySet());
        all.addAll(relations.keySet());
        return all.size() == constants.size() + functions.size() + relations.size()
                && all.stream().noneMatch(OTHER_DIALECTS::contains)
                && constants.stream().noneMatch(RESERVED::containsKey)
                && functions.keySet().stream().noneMatch(RESERVED::containsKey)
                && functions.values().stream().allMatch(arities -> arities.size() == 1)
                && relations.entrySet().stream().allMatch(entry -> entry.getValue().size() == 1
                        && entry.getValue().contains(RESERVED.getOrDefault(entry.getKey(),
                                entry.getValue().iterator().next())));
    }

    private static void countElement(Deque<String[]> lists) {
        if (!lists.isEmpty()) {
            lists.peek()[2] = String.valueOf(Integer.parseInt(lists.peek()[2]) + 1);
        }
    }

    private static boolean isGrammatical(String text) {
        try {
            Interpreter.parse(Interpreter.tokenize(text));
            return true;
        } catch (InvalidDescriptionException e) {
            return false;
        }
    }

    private static Program validate(String text) throws InvalidDescriptionException {
        return Interpreter.validate(Interpreter.parse(Interpreter.tokenize(text)));
    }

    private static List<String> errors(String text) {
        var exception = assertThrows(InvalidDescriptionException.class, () -> validate(text));
        assertTrue(exception.diagnostics().stream().allMatch(d -> d.level() == Diagnostic.Level.STATIC));
        return exception.diagnostics().stream().map(d -> d.line() + ":" + d.column() + " " + d.message()).toList();
    }

    private static List<Diagnostic> errorsOrEmpty(String text) {
        try {
            validate(text);
            return List.of();
        } catch (InvalidDescriptionException e) {
            return e.diagnostics();
        }
    }
}
