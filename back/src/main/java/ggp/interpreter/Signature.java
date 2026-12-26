package ggp.interpreter;

import java.util.Map;
import java.util.Set;

/**
 * Vocabulario de una descripción: los nombres que usa y el papel de cada uno (capítulo 4).
 *
 * @param constants objetos concretos, como {@code x} o {@code 3}
 * @param functions nombres que forman objetos, como {@code cell}, con su número de argumentos
 * @param relations nombres que forman afirmaciones, como {@code legal}, con su número de argumentos
 */
public record Signature(Set<String> constants, Map<String, Integer> functions, Map<String, Integer> relations) {
    public Signature {
        constants = Set.copyOf(constants);
        functions = Map.copyOf(functions);
        relations = Map.copyOf(relations);
    }
}
