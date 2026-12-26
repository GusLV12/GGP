package ggp.project;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ggp.interpreter.Diagnostic;
import ggp.interpreter.Interpreter;
import ggp.interpreter.InvalidDescriptionException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** RA-05: toda variable debe aparecer en alguna condición positiva del cuerpo (regla segura, capítulo 4). */
class SafetyTest {
    private static final String UNBOUND = " no toma su valor de ninguna condición positiva";
    private static final String PARTIALLY_BOUND = " solo toma su valor en algunas alternativas de un «or»";
    private static final Pattern VARIABLE = Pattern.compile("\\?\\w+");

    /** Los dos fragmentos de la tabla de descripciones defectuosas que violan la seguridad. */
    @Test
    void rejectsTheDefectiveDescriptionsOfTheReport() {
        assertEquals(List.of("1:12 «?p»" + UNBOUND), errors("(<= (legal ?p noop) (not (true (control ?p))))"));
        assertEquals(List.of("1:11 «?a»" + UNBOUND, "1:14 «?b»" + UNBOUND),
                errors("(<= (diff ?a ?b) (distinct ?a ?b))"));
    }

    /** La regla de «noop» corregida, como la explica el reporte, y los tres juegos. */
    @Test
    void acceptsSafeRules() throws Exception {
        for (String text : List.of("(<= (legal ?p noop) (role ?p) (not (true (control ?p))))",
                "(<= (p ?a) (distinct ?a ?b) (q (f ?a) ?b))", "(<= p (not q))",
                Descriptions.ticTacToe(), Descriptions.subtraction(), Descriptions.rastro())) {
            assertDoesNotThrow(() -> Interpreter.validate(Interpreter.parse(Interpreter.tokenize(text))));
        }
    }

    @Test
    void checksEveryPlaceThatNeedsAValue() {
        assertEquals(List.of("1:7 «?x»" + UNBOUND), errors("(role ?x)")); // un hecho no tiene condiciones
        assertEquals(List.of("1:14 «?x»" + UNBOUND), errors("(<= (p (f (g ?x))) q)"));
        assertEquals(List.of("1:15 «?x»" + UNBOUND), errors("(<= p (not (q ?x)))"));
        assertEquals(List.of("1:19 «?x»" + UNBOUND), errors("(<= p (distinct a ?x))"));
        assertEquals(List.of("1:17 «?x»" + UNBOUND), errors("(<= p (distinct ?x a))"));
    }

    /** Cada variable se informa una vez por regla, junto con los errores de otras comprobaciones. */
    @Test
    void reportsEachVariableOncePerRule() {
        assertEquals(List.of("1:8 «?x»" + UNBOUND, "2:8 «?x»" + UNBOUND,
                "2:13 «goal» lleva 2 argumentos y aquí tiene 1 argumento"),
                errors("(<= (p ?x) (not (q ?x)))\n(<= (p ?x) (goal a))"));
    }

    @Test
    void checksEveryAlternativeOfADisjunction() {
        assertEquals(List.of(), errors("(<= (p ?x) (or (q ?x) (r ?x)))"));
        assertEquals(List.of("1:8 «?x»" + PARTIALLY_BOUND), errors("(<= (p ?x) (or (q ?x) r))"));
        assertEquals(List.of("1:8 «?x»" + PARTIALLY_BOUND), errors("(<= (p ?x) (or (q ?x) (not (r ?x))))"));
        assertEquals(List.of("1:8 «?x»" + UNBOUND), errors("(<= (p ?x) (or (not (q ?x)) r))"));
        assertEquals(List.of(), errors("(<= (p ?x) (or (q ?x) r) (s ?x))"));
    }

    /** Compara con la definición aplicada a cada regla que resulta de separar los «or». */
    @Test
    void matchesTheDefinitionForRandomRules() {
        Random random = new Random(2027);
        int safe = 0;
        for (int round = 0; round < 5_000; round++) {
            String head = "(h" + randomArguments(random) + ")";
            List<List<String>> body = new ArrayList<>();
            for (int count = random.nextInt(4); count > 0; count--) {
                List<String> alternatives = new ArrayList<>();
                for (int option = random.nextInt(3); option >= 0; option--) {
                    alternatives.add(randomLiteral(random));
                }
                body.add(alternatives);
            }
            String conditions = body.stream()
                    .map(options -> " (or " + String.join(" ", options) + ")").collect(Collectors.joining());
            String text = "(<= " + head + conditions + ")";
            Set<String> expected = new HashSet<>();
            collectUnsafeVariables(head, body, 0, List.of(), expected);
            Set<String> actual = errors(text).stream().flatMap(e -> variables(e).stream()).collect(Collectors.toSet());
            assertEquals(expected, actual, text);
            safe += expected.isEmpty() ? 1 : 0;
        }
        assertTrue(safe > 500 && safe < 4_500, safe + " reglas seguras");
    }

    /** Recorre todas las combinaciones; en cada una aplica vars(h) ∪ vars(B⁻) ∪ vars(B≠) ⊆ vars(B⁺). */
    private static void collectUnsafeVariables(String head, List<List<String>> body, int next, List<String> chosen,
            Set<String> unsafe) {
        if (next < body.size()) {
            for (String alternative : body.get(next)) {
                List<String> extended = new ArrayList<>(chosen);
                extended.add(alternative);
                collectUnsafeVariables(head, body, next + 1, extended, unsafe);
            }
            return;
        }
        Set<String> needed = variables(head);
        Set<String> bound = new HashSet<>();
        for (String literal : chosen) {
            boolean positive = !literal.startsWith("(not") && !literal.startsWith("(distinct");
            (positive ? bound : needed).addAll(variables(literal));
        }
        needed.removeAll(bound);
        unsafe.addAll(needed);
    }

    private static String randomLiteral(Random random) {
        return switch (random.nextInt(6)) {
            case 0 -> "(not (h" + randomArguments(random) + "))";
            case 1 -> "(distinct" + randomArguments(random) + ")";
            default -> "(h" + randomArguments(random) + ")";
        };
    }

    private static String randomArguments(Random random) {
        List<String> terms = List.of("?x", "?y", "?z", "a", "(f ?x a)", "(f b (f ?y ?z))");
        return " " + terms.get(random.nextInt(terms.size())) + " " + terms.get(random.nextInt(terms.size()));
    }

    private static Set<String> variables(String text) {
        return VARIABLE.matcher(text).results().map(match -> match.group()).collect(Collectors.toSet());
    }

    private static List<String> errors(String text) {
        try {
            Interpreter.validate(Interpreter.parse(Interpreter.tokenize(text)));
            return List.of();
        } catch (InvalidDescriptionException e) {
            assertTrue(e.diagnostics().stream().allMatch(d -> d.level() == Diagnostic.Level.STATIC), e.getMessage());
            return e.diagnostics().stream().map(d -> d.line() + ":" + d.column() + " " + d.message()).toList();
        }
    }
}
