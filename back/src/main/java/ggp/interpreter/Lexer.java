package ggp.interpreter;

import java.util.ArrayList;
import java.util.List;

/**
 * Analizador léxico: divide el texto en tokens según las categorías del capítulo 4 (RA-01).
 *
 * <p>El alfabeto son los caracteres imprimibles de ASCII, el espacio, el tabulador y el salto de
 * línea, también dentro de los comentarios. El salto de Windows (CR LF) cuenta como uno solo.
 */
final class Lexer {
    private final String text;
    private final List<Token> tokens = new ArrayList<>();

    /** Índice del siguiente carácter por leer. */
    private int position;
    private int line = 1;
    /** Índice donde empieza la línea actual; permite calcular la columna. */
    private int lineStart;

    private Lexer(String text) {
        this.text = text;
    }

    static List<Token> tokenize(String text) throws InvalidDescriptionException {
        Lexer lexer = new Lexer(text);
        lexer.scan();
        return List.copyOf(lexer.tokens);
    }

    /** Recorre el texto; en cada vuelta, el carácter actual decide qué se lee. */
    private void scan() throws InvalidDescriptionException {
        while (position < text.length()) {
            char current = text.charAt(position);
            if (current == '\n') {
                position++;
                line++;
                lineStart = position;
            } else if (current == ' ' || current == '\t' || isWindowsLineBreak()) {
                position++;
            } else if (current == ';') {
                skipComment();
            } else if (current == '(') {
                addToken(Token.Type.OPEN_PAREN, position + 1);
            } else if (current == ')') {
                addToken(Token.Type.CLOSE_PAREN, position + 1);
            } else if (current == '?') {
                scanVariable();
            } else if (isNameCharacter(current)) {
                addToken(Token.Type.IDENTIFIER, findNameEnd(position));
            } else {
                throw unsupportedCharacter();
            }
        }
    }

    /** Una variable es {@code ?} seguido de un nombre; un {@code ?} aislado es un error. */
    private void scanVariable() throws InvalidDescriptionException {
        int nameStart = position + 1;
        int end = findNameEnd(nameStart);
        if (end == nameStart) {
            throw error("Falta el nombre de la variable después de «?»");
        }
        addToken(Token.Type.VARIABLE, end);
    }

    /** Guarda el token que va de la posición actual a {@code end} y avanza hasta ahí. */
    private void addToken(Token.Type type, int end) {
        tokens.add(new Token(type, text.substring(position, end), line, column()));
        position = end;
    }

    /** Descarta hasta el final de la línea, pero revisa que todo pertenezca al alfabeto. */
    private void skipComment() throws InvalidDescriptionException {
        while (position < text.length() && text.charAt(position) != '\n') {
            char current = text.charAt(position);
            if (!isPrintable(current) && current != '\t' && !isWindowsLineBreak()) {
                throw unsupportedCharacter();
            }
            position++;
        }
    }

    /** Coincidencia más larga: avanza mientras los caracteres puedan formar parte del nombre. */
    private int findNameEnd(int start) {
        int end = start;
        while (end < text.length() && isNameCharacter(text.charAt(end))) {
            end++;
        }
        return end;
    }

    private static boolean isPrintable(char character) {
        return character >= ' ' && character <= '~';
    }

    /** Los imprimibles, menos los que tienen una función especial en GDL. */
    private static boolean isNameCharacter(char character) {
        return isPrintable(character) && " ();?".indexOf(character) < 0;
    }

    private boolean isWindowsLineBreak() {
        return text.startsWith("\r\n", position);
    }

    private int column() {
        return position - lineStart + 1;
    }

    private InvalidDescriptionException unsupportedCharacter() {
        int codePoint = text.codePointAt(position);
        String visible = Character.isISOControl(codePoint) ? "" : "«" + Character.toString(codePoint) + "» ";
        return error("El carácter %s(U+%04X) no pertenece al alfabeto de GDL".formatted(visible, codePoint));
    }

    private InvalidDescriptionException error(String message) {
        return new InvalidDescriptionException(
                new Diagnostic(Diagnostic.Level.LEXICAL, message, line, column()));
    }
}
