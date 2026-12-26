package ggp.interpreter;

import java.util.List;
import java.util.Map;

/**
 * Descripción GDL válida, lista para interpretarse.
 *
 * @param rules reglas sin {@code or}: cada una se separó en una regla por alternativa
 * @param signature nombres que usa la descripción
 * @param strata nivel de cada relación; las de un nivel se calculan antes que las del siguiente, para que toda
 *     relación negada ya esté completa cuando se consulta
 */
public record Program(List<Rule> rules, Signature signature, Map<String, Integer> strata) {
    public Program {
        rules = List.copyOf(rules);
        strata = Map.copyOf(strata);
    }
}
