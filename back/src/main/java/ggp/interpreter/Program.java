package ggp.interpreter;

import java.util.List;

/**
 * Descripción que ya pasó la validación.
 *
 * @param rules reglas sin {@code or}: cada una se separó en una regla por alternativa
 * @param signature nombres que usa la descripción
 */
public record Program(List<Rule> rules, Signature signature) {
    public Program {
        rules = List.copyOf(rules);
    }
}
