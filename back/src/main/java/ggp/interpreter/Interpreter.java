package ggp.interpreter;

import java.util.List;

/**
 * Entrada al intérprete: lo que usa el resto del programa. Por ahora llega hasta el árbol de sintaxis;
 * falta validar las reglas y construir el modelo del juego.
 */
public final class Interpreter {
    private Interpreter() {
    }

    /**
     * Divide el texto de una descripción GDL en tokens.
     *
     * @throws InvalidDescriptionException si hay un carácter o una variable no válidos
     */
    public static List<Token> tokenize(String text) throws InvalidDescriptionException {
        return Lexer.tokenize(text);
    }

    /**
     * Arma las reglas a partir de los tokens.
     *
     * @throws InvalidDescriptionException si la secuencia no respeta la gramática
     */
    public static List<Rule> parse(List<Token> tokens) throws InvalidDescriptionException {
        return Parser.parse(tokens);
    }
}
