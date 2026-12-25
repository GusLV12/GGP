package ggp.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ggp.interpreter.Atom;
import ggp.interpreter.InvalidDescriptionException;
import ggp.interpreter.Diagnostic;
import ggp.interpreter.Interpreter;
import ggp.interpreter.Literal;
import ggp.interpreter.Rule;
import ggp.interpreter.Term;
import ggp.interpreter.Token;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * RA-02: aceptar exactamente las secuencias de L(G) y rechazar las demás con un diagnóstico localizado.
 *
 * <p>La referencia reduce la secuencia con las producciones de la tabla de la gramática del capítulo 4,
 * de adentro hacia afuera, hasta que no queda ninguna por aplicar. No comparte código ni método con el
 * analizador, que procede de afuera hacia adentro.
 */
class ParserTest {
    /** Una letra por token: a, identificador; v, variable; las conectivas son {@code < n d o}. */
    private static final Map<Character, String> TOKENS = Map.of('(', "(", ')', ")", 'a', "a", 'v', "?v",
            '<', "<=", 'n', "not", 'd', "distinct", 'o', "or");
    private static final Pattern COMPOUND = Pattern.compile("\\(a[avC]+\\)");
    private static final Pattern LITERAL = Pattern.compile("\\(n[aC]\\)|\\(d[avC]{2}\\)|\\(o[aCL]+\\)");
    private static final Pattern RULE = Pattern.compile("\\(<[aC][aCL]*\\)");
    private static final Pattern DESCRIPTION = Pattern.compile("[aCR]*");

    private static boolean belongsToGrammar(String s) {
        String before;
        do {
            before = s;
            s = COMPOUND.matcher(s).replaceAll("C");
            s = LITERAL.matcher(s).replaceAll("L");
            s = RULE.matcher(s).replaceAll("R");
        } while (!s.equals(before));
        return DESCRIPTION.matcher(s).matches();
    }

    private static boolean accepts(String letters) {
        List<Token> tokens = new ArrayList<>();
        for (int i = 0; i < letters.length(); i++) {
            char c = letters.charAt(i);
            Token.Type type = switch (c) {
                case '(' -> Token.Type.OPEN_PAREN;
                case ')' -> Token.Type.CLOSE_PAREN;
                case 'v' -> Token.Type.VARIABLE;
                default -> Token.Type.IDENTIFIER;
            };
            tokens.add(new Token(type, TOKENS.get(c), 1, i + 1));
        }
        try {
            Interpreter.parse(tokens);
            return true;
        } catch (InvalidDescriptionException e) {
            Diagnostic d = e.diagnostic();
            assertEquals(Diagnostic.Level.SYNTACTIC, d.level());
            assertTrue(d.line() == 1 && d.column() >= 1 && d.column() <= letters.length(), "fuera del texto: " + d);
            return false;
        }
    }

    /** Compara todas las secuencias del largo de {@code s} o solo las de paréntesis balanceados. */
    private static int[] compare(char[] s, int i, int depth, boolean balancedOnly) {
        int[] counts = new int[2];
        if (i == s.length) {
            String letters = new String(s);
            boolean isValid = belongsToGrammar(letters);
            assertEquals(isValid, accepts(letters), () -> "secuencia: " + letters);
            return new int[] {1, isValid ? 1 : 0};
        }
        for (char c : "()av<ndo".toCharArray()) {
            int n = depth + (c == '(' ? 1 : c == ')' ? -1 : 0);
            if (!balancedOnly || n >= 0 && n <= s.length - i - 1) {
                s[i] = c;
                int[] r = compare(s, i + 1, n, balancedOnly);
                counts[0] += r[0];
                counts[1] += r[1];
            }
        }
        return counts;
    }

    @Test
    void matchesTheGrammarForEveryShortSequence() {
        int total = 0;
        int valid = 0;
        for (int length = 0; length <= 6; length++) {
            int[] r = compare(new char[length], 0, 0, false);
            total += r[0];
            valid += r[1];
        }
        assertEquals(299_593, total); // 8^0 + 8^1 + … + 8^6
        assertTrue(valid > 0);
        // Con 7 y 8 tokens ya caben «not», «distinct» y «or» dentro de una regla.
        for (int length = 7; length <= 8; length++) {
            assertTrue(compare(new char[length], 0, 0, true)[1] > 0);
        }
    }

    @Test
    void matchesTheGrammarForAlteredTicTacToe() throws Exception {
        StringBuilder ticTacToe = new StringBuilder();
        for (Token t : Interpreter.tokenize(Descriptions.ticTacToe())) {
            ticTacToe.append(TOKENS.entrySet().stream().filter(e -> e.getValue().equals(t.text())).findFirst()
                    .map(Map.Entry::getKey).orElse(t.type() == Token.Type.VARIABLE ? 'v' : 'a'));
        }
        assertTrue(belongsToGrammar(ticTacToe.toString()) && accepts(ticTacToe.toString()));
        Random random = new Random(2027);
        int rejected = 0;
        for (int round = 0; round < 5_000; round++) {
            StringBuilder s = new StringBuilder(ticTacToe);
            for (int changes = 1 + random.nextInt(2); changes > 0; changes--) {
                int index = random.nextInt(s.length());
                char c = "()av<ndo".charAt(random.nextInt(8));
                switch (random.nextInt(3)) {
                    case 0 -> s.deleteCharAt(index);
                    case 1 -> s.insert(index, c);
                    default -> s.setCharAt(index, c);
                }
            }
            boolean isValid = belongsToGrammar(s.toString());
            assertEquals(isValid, accepts(s.toString()), () -> "secuencia: " + s);
            rejected += isValid ? 0 : 1;
        }
        assertTrue(rejected > 1_000 && rejected < 5_000, "rechazadas: " + rejected);
    }

    @Test
    void writesTheTreeBackToTheSameTokens() throws Exception {
        String allLiterals = "(<= (p ?x) (or (q ?x) (not (r ?x))) (distinct ?x a))";
        for (String text : List.of(Descriptions.ticTacToe(), Descriptions.subtraction(), allLiterals)) {
            List<String> tokens = Interpreter.tokenize(text).stream().map(Token::text).toList();
            StringBuilder written = new StringBuilder();
            parseText(text).forEach(r -> written.append(r).append('\n'));
            assertEquals(tokens, Interpreter.tokenize(written.toString()).stream().map(Token::text).toList());
        }
    }

    /** Una descripción es un conjunto de reglas: dónde está escrita cada una no la hace distinta. */
    @Test
    void comparesRulesRegardlessOfTheirPlace() throws Exception {
        List<Rule> ticTacToe = parseText(Descriptions.ticTacToe());
        assertEquals(ticTacToe, parseText("\n\n  " + Descriptions.ticTacToe().replace(" ", "  ")));
        assertEquals(41, new HashSet<>(ticTacToe).size());
        assertEquals(41, new HashSet<>(parseText(Descriptions.ticTacToe() + Descriptions.ticTacToe())).size());
        List<Rule> r = parseText("(p x) (p y) (p ?x) (q x) (p (x x)) (p x x) (<= (p x) (q x)) (<= (p x) (not (q x)))");
        assertEquals(r.size(), new HashSet<>(r).size()); // y las distintas siguen siendo distintas
    }

    /** Signatura que el capítulo 4 da para el Gato: constantes, funciones y relaciones con su aridad. */
    @Test
    void findsTheTicTacToeSignatureOfTheReport() throws Exception {
        Set<String> constants = new TreeSet<>();
        Set<String> functions = new TreeSet<>();
        Set<String> relations = new TreeSet<>();
        Set<String> domains = Set.of("base", "input", "index", "filler"); // no están en los códigos del capítulo 3
        List<Rule> rules = parseText(Descriptions.ticTacToe()).stream()
                .filter(r -> !domains.contains(r.head().name().text())).toList();
        assertEquals(31, rules.size());
        for (Rule r : rules) {
            collect(r.head(), constants, functions, relations);
            for (Literal l : r.body()) {
                switch (l) {
                    case Literal.Positive p -> collect(p.atom(), constants, functions, relations);
                    case Literal.Negative n -> collect(n.atom(), constants, functions, relations);
                    case Literal.Distinct d -> {
                        collect(d.left(), constants, functions);
                        collect(d.right(), constants, functions);
                    }
                    case Literal.Disjunction d -> throw new AssertionError("el Gato no usa «or»");
                }
            }
        }
        assertEquals(new TreeSet<>(Set.of("x", "o", "b", "1", "2", "3", "noop", "0", "50", "100")), constants);
        assertEquals(new TreeSet<>(Set.of("cell/3", "control/1", "mark/2")), functions);
        assertEquals(new TreeSet<>(Set.of("role/1", "init/1", "true/1", "does/2", "legal/2", "next/1", "terminal/0",
                "goal/2", "line/1", "open/0", "board_full/0")), relations);
    }

    private static void collect(Atom a, Set<String> constants, Set<String> functions, Set<String> relations) {
        relations.add(a.name().text() + "/" + a.arguments().size());
        a.arguments().forEach(t -> collect(t, constants, functions));
    }

    private static void collect(Term t, Set<String> constants, Set<String> functions) {
        switch (t) {
            case Term.Variable v -> { }
            case Term.Constant c -> constants.add(c.name().text());
            case Term.Function f -> {
                functions.add(f.name().text() + "/" + f.arguments().size());
                f.arguments().forEach(x -> collect(x, constants, functions));
            }
        }
    }

    /** Las once descripciones defectuosas del capítulo 4: dos fallan por su forma y nueve necesitan validación. */
    @Test
    void rejectsTheTwoMalformedDescriptionsOfTheReport() throws Exception {
        assertEquals("1:1", rejectionPlace("(<= (legal ?p noop) (role ?p)"));
        assertEquals("1:7", rejectionPlace("(role not)"));
        for (String wellFormed : List.of(
                "(cell 1 1) (cell 1 1 b)",
                "(<= (legal ?p noop) (not (true (control ?p))))",
                "(<= (diff ?a ?b) (distinct ?a ?b))",
                "(<= turno_x (not turno_o)) (<= turno_o (not turno_x))",
                "(<= (num (s ?x)) (num ?x))",
                "(<= (legal o noop) (does x (mark 2 2)))",
                "(<= (init (control o)) (true (control x)))",
                "(<= (true (control o)) (true (control x)))",
                "(sees x (cell 1 1 o))")) {
            assertFalse(parseText(wellFormed).isEmpty());
        }
    }

    @Test
    void pointsToThePlaceOfTheError() throws Exception {
        assertEquals("35:1", rejectionPlace(Descriptions.defectiveTicTacToe()));
        assertEquals("2:9", rejectionPlace("(role x)\n(role o))"));
        assertEquals("1:2", rejectionPlace("(terminal)"));
        assertEquals("1:8", rejectionPlace("(<= p (distinct a))"));
        assertEquals("1:8", rejectionPlace("(<= p (distinct a b c))"));
        assertEquals("1:8", rejectionPlace("(<= p (not a b))"));
        assertEquals("1:8", rejectionPlace("(<= p (or))"));
        assertEquals("1:2", rejectionPlace("()"));
        assertEquals("3:1", rejectionPlace("(role x)\n\n(role (f a)"));
        assertEquals("2:5", rejectionPlace("(<= (legal ?p noop)\n    (role ?p")); // la más interna de las dos abiertas
        assertEquals("2:5", rejectionPlace("(<= (legal ?p noop)\n    (role ?p\n(<= terminal (line x))"));
    }

    /** Solo falta un paréntesis si en el archivo se abren más de los que se cierran. */
    @Test
    void tellsANestedRuleFromAMissingParenthesis() {
        String nested = "Una regla «<=» no puede ir dentro de otra lista";
        String missing = "Falta cerrar el paréntesis que se abre aquí";
        assertEquals("1:4 " + nested, rejection("(p (<= a b))"));
        assertEquals("1:5 " + nested, rejection("(<= (<= a b) c)"));
        assertEquals("2:5 " + nested, rejection("(<= p\n    (<= a b))\n(role x)"));
        assertEquals("1:11 " + nested, rejection("(<= p (or (<= a b)))"));
        assertEquals("1:1 " + missing, rejection("(p (<= a b)"));
        assertEquals("1:1 " + missing, rejection("(<= p q\n(<= a b)"));
        assertEquals("2:5 " + missing, rejection("(<= p\n    (q ?x\n(<= a b)\n(role x)"));
    }

    private static String rejection(String text) {
        var exception = assertThrows(InvalidDescriptionException.class, () -> parseText(text));
        return rejectionPlace(text) + " " + exception.diagnostic().message();
    }

    @Test
    void rejectsExcessiveNestingWithoutStackOverflow() throws Exception {
        assertEquals(1, parseText("(f ".repeat(500) + "a" + ")".repeat(500)).size());
        String tooDeep = "(f ".repeat(100_000) + "a" + ")".repeat(100_000);
        assertEquals("1:1501", rejectionPlace(tooDeep)); // la lista 501 empieza en la columna 3 · 500 + 1
    }

    private static List<Rule> parseText(String text) throws InvalidDescriptionException {
        return Interpreter.parse(Interpreter.tokenize(text));
    }

    private static String rejectionPlace(String text) {
        Diagnostic d = assertThrows(InvalidDescriptionException.class, () -> parseText(text)).diagnostic();
        assertEquals(Diagnostic.Level.SYNTACTIC, d.level());
        return d.line() + ":" + d.column();
    }
}
