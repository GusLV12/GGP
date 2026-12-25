package ggp.interpreter;

import java.io.Serializable;

/** Explica por qué se rechaza una descripción y en qué lugar del archivo está el problema. */
public record Diagnostic(Level level, String message, int line, int column) implements Serializable {

    /** Etapa del análisis que encontró el error. */
    public enum Level {
        LEXICAL("Léxico"),
        SYNTACTIC("Sintáctico");

        private final String label;

        Level(String label) {
            this.label = label;
        }

        /** Nombre en español, tal como lo muestra la interfaz. */
        public String label() {
            return label;
        }
    }

    @Override
    public String toString() {
        return "%s (línea %d, columna %d): %s".formatted(level.label(), line, column, message);
    }
}
