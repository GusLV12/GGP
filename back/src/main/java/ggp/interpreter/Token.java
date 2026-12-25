package ggp.interpreter;

import java.util.Objects;

/**
 * Pieza mínima del texto, como un paréntesis o un nombre, con el lugar donde empieza.
 *
 * <p>La línea y la columna se cuentan desde 1 y solo sirven para señalar errores. No cuentan al
 * comparar: la {@code x} de una línea es igual a la {@code x} de otra.
 */
public record Token(Type type, String text, int line, int column) {

    /** Categorías léxicas que producen tokens; los espacios y los comentarios se descartan. */
    public enum Type { OPEN_PAREN, CLOSE_PAREN, IDENTIFIER, VARIABLE }

    /** Un {@code record} compara todos sus datos; aquí se deja fuera la posición. */
    @Override
    public boolean equals(Object other) {
        return other instanceof Token token && type == token.type && text.equals(token.text);
    }

    /** Usa los mismos datos que {@code equals}, como exigen colecciones del tipo {@code HashSet}. */
    @Override
    public int hashCode() {
        return Objects.hash(type, text);
    }
}
