package ggp.interpreter;

import java.util.List;

/**
 * Lectura de una descripción: lo que usa el resto del programa para pasar del texto a reglas válidas. Las
 * deducciones con esas reglas están en {@code ggp.inference}.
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

    /**
     * Comprueba que las reglas tengan sentido y las deja listas para usarse, sin {@code or}.
     *
     * @throws InvalidDescriptionException con todos los errores encontrados, en el orden del archivo
     */
    public static Program validate(List<Rule> rules) throws InvalidDescriptionException {
        return Validator.validate(rules);
    }
}
