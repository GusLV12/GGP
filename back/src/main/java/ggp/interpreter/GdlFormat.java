package ggp.interpreter;

import java.util.List;
import java.util.stream.Collectors;

/** Escribe en GDL las partes del árbol de sintaxis. */
final class GdlFormat {
    private GdlFormat() {
    }

    /** Lista de GDL: el nombre y sus elementos entre paréntesis. */
    static String list(String name, List<?> elements) {
        return elements.stream()
                .map(element -> " " + element)
                .collect(Collectors.joining("", "(" + name, ")"));
    }
}
