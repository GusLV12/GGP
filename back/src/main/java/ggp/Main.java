package ggp;

import ggp.interpreter.Interpreter;
import ggp.interpreter.InvalidDescriptionException;
import ggp.interpreter.Rule;
import ggp.interpreter.Token;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;

/** Revisa el léxico y la gramática de un archivo de reglas desde la terminal. */
public final class Main {
    private static final int VALID = 0;
    private static final int REJECTED = 1;
    private static final int USAGE_ERROR = 2;

    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private Main() {
    }

    public static void main(String[] args) {
        System.exit(run(args));
    }

    /** Devuelve el código de salida: 0, archivo correcto; 1, rechazado; 2, no se pudo revisar. */
    private static int run(String[] args) {
        if (args.length != 1) {
            System.err.println("Uso: java -cp target/classes ggp.Main <archivo.gdl>");
            return USAGE_ERROR;
        }
        try {
            List<Token> tokens = Interpreter.tokenize(readDescription(Path.of(args[0])));
            List<Rule> rules = Interpreter.parse(tokens);
            System.out.printf("Léxico y gramática correctos: %d tokens, %d sentencias. Falta validar las reglas.%n",
                    tokens.size(), rules.size());
            return VALID;
        } catch (InvalidDescriptionException e) {
            System.out.println(e.getMessage());
            return REJECTED;
        } catch (IOException | InvalidPathException e) {
            System.err.println("No se pudo leer el archivo como texto UTF-8: " + args[0]);
            return USAGE_ERROR;
        }
    }

    /** Lee el archivo como UTF-8 y quita la marca inicial (BOM) que agregan algunos editores de Windows. */
    public static String readDescription(Path file) throws IOException {
        String text = Files.readString(file);
        return text.startsWith(BYTE_ORDER_MARK) ? text.substring(BYTE_ORDER_MARK.length()) : text;
    }
}
