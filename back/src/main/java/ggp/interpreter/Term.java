package ggp.interpreter;

import java.util.List;

/**
 * Objeto del que hablan las reglas. Es {@code sealed}: solo existen estas tres clases de término y el
 * compilador avisa si algún {@code switch} olvida una.
 */
public sealed interface Term {
    /** Token que da nombre al término; conserva su lugar en el archivo. */
    Token name();

    /** Valor por descubrir, como {@code ?p}. */
    record Variable(Token name) implements Term {
        @Override
        public String toString() {
            return name.text();
        }
    }

    /** Objeto concreto, como {@code x} o {@code 3}. */
    record Constant(Token name) implements Term {
        @Override
        public String toString() {
            return name.text();
        }
    }

    /** Objeto formado por otros, como {@code (cell 1 1 b)}. */
    record Function(Token name, List<Term> arguments) implements Term {
        public Function {
            arguments = List.copyOf(arguments); // copia que nadie puede modificar
        }

        @Override
        public String toString() {
            return GdlFormat.list(name.text(), arguments);
        }
    }
}
