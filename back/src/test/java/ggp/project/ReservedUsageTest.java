package ggp.project;

import static ggp.project.Validation.errors;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** RA-08: tabla de restricciones de uso de las relaciones reservadas del capítulo 4. */
class ReservedUsageTest {
    private static final Map<String, String> ATOMS = Map.of("role", "(role x)", "init", "(init a)", "true", "(true a)",
            "does", "(does x a)", "legal", "(legal x a)", "next", "(next a)", "terminal", "terminal",
            "goal", "(goal x 1)", "base", "(base a)", "input", "(input x a)");
    private static final Set<String> ONLY_IN_HEADS = Set.of("init", "next");
    private static final Set<String> ONLY_IN_BODIES = Set.of("true", "does");
    /** Columna «Restricción» de la tabla: de qué no puede depender cada relación. */
    private static final Map<String, Set<String>> FORBIDDEN = Map.of(
            "init", Set.of("true", "does", "legal", "next", "terminal", "goal"),
            "legal", Set.of("does"), "terminal", Set.of("does"), "goal", Set.of("does"),
            "base", Set.of("true", "does"), "input", Set.of("true", "does"));

    /** Prueba cada par de relaciones, en forma directa, negada y a través de una relación intermedia. */
    @Test
    void matchesTheTableForEveryPair() {
        ATOMS.forEach((head, headAtom) -> ATOMS.forEach((body, bodyAtom) -> {
            if (head.equals(body)) {
                return; // la recursión se prueba aparte
            }
            boolean allowed = !head.equals("role") && !ONLY_IN_BODIES.contains(head) && !ONLY_IN_HEADS.contains(body)
                    && !FORBIDDEN.getOrDefault(head, Set.of()).contains(body);
            for (String text : List.of("(<= " + headAtom + " " + bodyAtom + ")",
                    "(<= " + headAtom + " (not " + bodyAtom + "))", "(<= " + headAtom + " (or q " + bodyAtom + "))",
                    "(<= " + headAtom + " p) (<= p q) (<= q " + bodyAtom + ")")) {
                assertEquals(allowed, errors(text).isEmpty(), text);
            }
        }));
    }

    @Test
    void allowsFactsExceptForStateAndMoves() {
        ATOMS.forEach((name, atom) -> assertEquals(!ONLY_IN_BODIES.contains(name), errors(atom).isEmpty(), atom));
    }

    @Test
    void explainsEachError() {
        assertEquals(List.of("1:6 «role» solo puede declararse con hechos, sin condiciones"),
                errors("(<= (role x) p)"));
        assertEquals(List.of("1:2 «does» no puede ser la conclusión de una regla ni un hecho"),
                errors("(does x a)"));
        assertEquals(List.of("1:8 «next» solo puede usarse como conclusión de una regla"),
                errors("(<= p (next a))"));
        assertEquals(List.of("1:13 «init» solo puede usarse como conclusión de una regla"),
                errors("(<= p (not (init a)))"));
    }

    /**
     * Confundir «next» con «true» en un lugar del Gato produce un solo error, en ese lugar. Las reglas que
     * consultan «true» están bien y no deben señalarse.
     */
    @Test
    void reportsOneErrorPerMisplacedRelation() throws Exception {
        String text = Descriptions.ticTacToe();
        assertEquals(5, checkEachReplacement(text, "(<= (next ", "(<= (true ",
                "«true» no puede ser la conclusión de una regla ni un hecho"));
        assertEquals(20, checkEachReplacement(text, "(true ", "(next ",
                "«next» solo puede usarse como conclusión de una regla"));
        // tampoco cuentan como recursión ni como dependencia
        assertEquals(1, errors("(<= (true (f ?x)) (true ?x))").size());
        assertEquals(1, errors("(<= (next (f ?x)) (next ?x))").size());
        assertEquals(1, errors("(<= (init a) (next a))").size());
    }

    /** Cambia cada aparición por separado y devuelve cuántas había. */
    private static int checkEachReplacement(String text, String original, String replacement, String message) {
        int count = 0;
        for (int at = text.indexOf(original); at >= 0; at = text.indexOf(original, at + 1)) {
            String altered = text.substring(0, at) + replacement + text.substring(at + original.length());
            List<String> errors = errors(altered);
            assertEquals(1, errors.size(), errors::toString);
            assertTrue(errors.getFirst().endsWith(message), errors::toString);
            count++;
        }
        return count;
    }

    /** El error señala la condición por la que entra la dependencia, no las relaciones intermedias. */
    @Test
    void pointsToTheConditionThatBringsTheDependency() {
        assertEquals(List.of("1:17 «legal» no puede depender de «does», y depende a través de «p»"),
                errors("(<= (legal x a) p)\n(<= p q)\n(<= q (does x a))"));
        assertEquals(List.of("1:16 «base» no puede depender de «true» ni «does», y depende a través de «p»"),
                errors("(<= (base a) q p)\n(<= p (true a) (does x a))"));
        // «goal» solo depende de «does» por la segunda regla; la primera, que pasa por el ciclo, no tiene la culpa
        assertEquals(List.of("2:17 «goal» no puede depender de «does»"),
                errors("(<= (goal x 1) p)\n(<= (goal x 1) (does x a))\n(<= p (goal x 1))"));
    }
}
