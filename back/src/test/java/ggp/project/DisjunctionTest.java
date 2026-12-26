package ggp.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ggp.interpreter.Interpreter;
import ggp.interpreter.InvalidDescriptionException;
import ggp.interpreter.Literal;
import ggp.interpreter.Rule;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Normalización del capítulo 4: una regla con «or» se reemplaza por una regla por cada alternativa. */
class DisjunctionTest {
    @Test
    void writesOneRulePerAlternative() throws Exception {
        assertEquals(List.of("(<= p a c)", "(<= p (not b) c)"), expand("(<= p (or a (not b)) c)"));
        assertEquals(List.of("(<= p a c)", "(<= p a d)", "(<= p b c)", "(<= p b d)"),
                expand("(<= p (or a b) (or c d))"));
        assertEquals(List.of("(<= p a)", "(<= p b)", "(<= p c)"), expand("(<= p (or a (or b c)))"));
        assertEquals(List.of("(<= p a b)"), expand("(<= p (or a) b)"));
        assertEquals(List.of("(role x)", "(<= p a)"), expand("(role x) (<= p a)"));
    }

    /** La cabeza se deriva con las reglas nuevas en los mismos casos que con la original. */
    @Test
    void preservesTheMeaning() throws Exception {
        Random random = new Random(2027);
        for (int round = 0; round < 1_000; round++) {
            StringBuilder text = new StringBuilder("(<= p");
            for (int count = random.nextInt(5); count > 0; count--) {
                text.append(' ').append(randomLiteral(random, 2));
            }
            List<Rule> original = parse(text.append(')').toString());
            List<Rule> expanded = Interpreter.validate(original).rules();
            for (int facts = 0; facts < 16; facts++) { // todas las combinaciones de a, b, c y d
                int known = facts;
                boolean expected = original.getFirst().body().stream().allMatch(l -> holds(l, known));
                boolean actual = expanded.stream().anyMatch(r -> r.body().stream().allMatch(l -> holds(l, known)));
                assertEquals(expected, actual, () -> text + " con los hechos " + known);
            }
        }
    }

    @Test
    void rejectsARuleWithTooManyCombinations() throws Exception {
        assertEquals(512, expand("(<= p" + " (or a b)".repeat(9) + ")").size());
        for (int count : List.of(10, 100, 10_000)) { // con 100 ya no cabrían en memoria
            var exception = assertThrows(InvalidDescriptionException.class,
                    () -> expand("(role x)\n(<= p" + " (or a b)".repeat(count) + ")"));
            assertEquals("Estático (línea 2, columna 5): Los «or» de esta regla dan más de 1000 combinaciones",
                    exception.getMessage());
        }
    }

    /** Aunque cada regla respete su tope, el total de condiciones copiadas también está limitado. */
    @Test
    void rejectsADescriptionThatGrowsTooMuch() throws Exception {
        String rule = "(<= p" + " (or a b)".repeat(9) + " c".repeat(991) + ")\n"; // 512 copias de 1000 condiciones
        assertEquals(512, expand(rule).size());
        for (int count : List.of(2, 5)) {
            var exception = assertThrows(InvalidDescriptionException.class, () -> expand(rule.repeat(count)));
            assertEquals("Estático (línea 2, columna 5): Al separar los «or», la descripción pasa de 1000000 "
                    + "condiciones", exception.getMessage());
        }
    }

    /** El tope total solo cuenta las reglas con «or»; un archivo grande sin ellos se acepta. */
    @Test
    void acceptsALongRuleWithoutDisjunctions() throws Exception {
        assertEquals(1, expand("(<= p" + " c".repeat(1_000_001) + ")").size());
    }

    private static String randomLiteral(Random random, int depth) {
        String atom = String.valueOf("abcd".charAt(random.nextInt(4)));
        return switch (random.nextInt(depth > 0 ? 4 : 2)) {
            case 0 -> atom;
            case 1 -> "(not " + atom + ")";
            default -> "(or " + randomLiteral(random, depth - 1) + " " + randomLiteral(random, depth - 1) + ")";
        };
    }

    /** Valor de un literal cuando los hechos conocidos son los bits encendidos de {@code facts}. */
    private static boolean holds(Literal literal, int facts) {
        return switch (literal) {
            case Literal.Positive positive -> (facts >> "abcd".indexOf(positive.atom().toString()) & 1) == 1;
            case Literal.Negative negative -> !holds(new Literal.Positive(negative.atom()), facts);
            case Literal.Disjunction either -> either.alternatives().stream().anyMatch(l -> holds(l, facts));
            case Literal.Distinct distinct -> throw new AssertionError("no se usa en esta prueba");
        };
    }

    private static List<String> expand(String text) throws InvalidDescriptionException {
        List<Rule> rules = Interpreter.validate(parse(text)).rules();
        assertTrue(rules.stream().flatMap(r -> r.body().stream()).noneMatch(l -> l instanceof Literal.Disjunction));
        return rules.stream().map(Rule::toString).toList();
    }

    private static List<Rule> parse(String text) throws InvalidDescriptionException {
        return Interpreter.parse(Interpreter.tokenize(text));
    }
}
