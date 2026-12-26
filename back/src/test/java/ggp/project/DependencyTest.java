package ggp.project;

import static ggp.project.Validation.errors;
import static ggp.project.Validation.validate;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** RA-06 y RA-07: estratificación y restricción de la recursión. */
class DependencyTest {
    /** Los estratos del ejemplo del reporte; «base», «input» y sus auxiliares no dependen de nada negado. */
    @Test
    void findsTheTicTacToeStrataOfTheReport() throws Exception {
        Map<String, Integer> strata = new HashMap<>();
        List.of("role", "init", "true", "does", "line", "open", "base", "input", "index", "filler")
                .forEach(name -> strata.put(name, 0));
        List.of("legal", "next", "board_full", "goal", "terminal").forEach(name -> strata.put(name, 1));
        assertEquals(strata, validate(Descriptions.ticTacToe()).strata());
    }

    @Test
    void acceptsTheOtherGames() throws Exception {
        assertEquals(List.of(), errors(Descriptions.subtraction()));
        assertEquals(List.of(), errors(Descriptions.rastro()));
    }

    @Test
    void rejectsNegationInsideACycle() {
        assertEquals(List.of("1:12 «p» depende de su propia negación"), errors("(<= p (not p))"));
        assertEquals(List.of("1:12 «p» depende de que no se cumpla «q», y «q» depende de «p»"),
                errors("(<= p (not q)) (<= q r) (<= r p)"));
        assertEquals(List.of("1:18 «p» depende de su propia negación"), errors("(<= p (or q (not p)))"));
        assertEquals(List.of(), errors("(<= p (not q)) (<= q r) (<= r s)"));
    }

    /** Recursión que muchos juegos necesitan: casillas alcanzables a partir de otra. */
    @Test
    void acceptsBoundedRecursion() throws Exception {
        String reachable = "(start a) (next_to a b) (next_to b c)\n(<= (reach ?x) (start ?x))\n"
                + "(<= (reach ?y) (reach ?x) (next_to ?x ?y))";
        assertEquals(Map.of("start", 0, "next_to", 0, "reach", 0), validate(reachable).strata());
        assertEquals(List.of(), errors("(<= (p ?x) (p ?x)) (<= (p (f ?x)) (p (f ?x))) (<= (p ?x) (q ?x) (p (f a)))"));
    }

    @Test
    void rejectsArgumentsThatMayGrow() {
        String message = "» debe repetirse como argumento de la conclusión o tomar su valor de una relación "
                + "fuera del ciclo";
        assertEquals(List.of("1:21 En la recursión de «p», «?x" + message), errors("(<= (p (f ?x) a) (p ?x a))"));
        assertEquals(List.of("1:16 En la recursión de «p», «(f ?x)" + message), 
                errors("(<= (p ?x) (p (f ?x)) (q ?x))"));
        // el ciclo pasa por otra relación y la variable solo aparece dentro del ciclo
        assertEquals(List.of("1:19 En la recursión de «p», «?x" + message), 
                errors("(<= (p (f ?x)) (q ?x)) (<= (q ?x) (p ?x))"));
        // una alternativa del «or» no da valor a la variable
        assertEquals(List.of("1:19 En la recursión de «p», «?x" + message),
                errors("(<= (p (f ?x)) (p ?x) (or (q ?x) r))"));
        assertEquals(List.of(), errors("(<= (p (f ?x)) (p ?x) (or (q ?x) (r ?x)))"));
    }

    /** Compara con la definición: cierre transitivo para los ciclos y la menor σ que cumple las desigualdades. */
    @Test
    void matchesTheDefinitionForRandomPrograms() throws Exception {
        Random random = new Random(2027);
        int stratified = 0;
        for (int round = 0; round < 5_000; round++) {
            int size = 2 + random.nextInt(5);
            boolean[][] positive = new boolean[size][size];
            boolean[][] negative = new boolean[size][size];
            StringBuilder text = new StringBuilder();
            for (int count = 1 + random.nextInt(7); count > 0; count--) {
                int source = random.nextInt(size);
                int target = random.nextInt(size);
                boolean negated = random.nextInt(3) == 0;
                (negated ? negative : positive)[source][target] = true;
                String condition = negated ? "(not r" + source + ")" : "r" + source;
                text.append("(<= r").append(target).append(' ').append(condition).append(")\n");
            }
            boolean[][] path = transitiveClosure(positive, negative);
            boolean expected = true;
            for (int source = 0; source < size; source++) {
                for (int target = 0; target < size; target++) {
                    expected &= !(negative[source][target] && (source == target || path[target][source]));
                }
            }
            assertEquals(expected, errors(text.toString()).isEmpty(), text::toString);
            if (expected) {
                stratified++;
                int[] minimal = minimalStrata(positive, negative);
                validate(text.toString()).strata().forEach((name, stratum) ->
                        assertEquals(minimal[name.charAt(1) - '0'], stratum, () -> name + " en\n" + text));
            }
        }
        assertTrue(stratified > 1_000 && stratified < 4_500, stratified + " estratificados");
    }

    /** Una cadena larga de relaciones no agota la pila de llamadas. */
    @Test
    void handlesLongChains() throws Exception {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < 50_000; i++) {
            text.append("(<= r").append(i + 1).append(" (not r").append(i).append("))\n");
        }
        assertEquals(50_000, validate(text.toString()).strata().get("r50000"));
    }

    /** Reglas válidas pero muy grandes: el tiempo debe crecer con el tamaño del archivo, no más rápido. */
    @Test
    void handlesLargeRules() {
        String nested = "(or ".repeat(400) + "(q ?x)" + " (q ?x))".repeat(400);
        String repeated = " (p ?x)".repeat(20_000);
        StringBuilder variables = new StringBuilder();
        for (int i = 0; i < 20_000; i++) {
            variables.append(" ?v").append(i);
        }
        assertTimeoutPreemptively(Duration.ofSeconds(20), () -> {
            assertEquals(List.of(), errors("(<= (p ?x) " + nested + ")"));
            assertEquals(List.of(), errors("(<= (p ?x)" + repeated + ")"));
            assertEquals(20_000, errors("(<= (p" + variables + ")" + " (q a)".repeat(20_000) + ")").size());
        });
    }

    private static boolean[][] transitiveClosure(boolean[][] positive, boolean[][] negative) {
        int size = positive.length;
        boolean[][] path = new boolean[size][size];
        for (int from = 0; from < size; from++) {
            for (int to = 0; to < size; to++) {
                path[from][to] = positive[from][to] || negative[from][to];
            }
        }
        for (int middle = 0; middle < size; middle++) {
            for (int from = 0; from < size; from++) {
                for (int to = 0; to < size; to++) {
                    path[from][to] |= path[from][middle] && path[middle][to];
                }
            }
        }
        return path;
    }

    /** Parte de cero y sube cada nivel solo lo necesario, hasta que ninguno cambia. */
    private static int[] minimalStrata(boolean[][] positive, boolean[][] negative) {
        int[] strata = new int[positive.length];
        for (int pass = 0; pass <= strata.length; pass++) {
            for (int source = 0; source < strata.length; source++) {
                for (int target = 0; target < strata.length; target++) {
                    if (positive[source][target]) {
                        strata[target] = Math.max(strata[target], strata[source]);
                    }
                    if (negative[source][target]) {
                        strata[target] = Math.max(strata[target], strata[source] + 1);
                    }
                }
            }
        }
        return strata;
    }
}
