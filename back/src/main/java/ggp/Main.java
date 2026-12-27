package ggp;

import ggp.game.Game;
import ggp.game.Position;
import ggp.inference.InferenceLimitException;
import ggp.interpreter.Interpreter;
import ggp.interpreter.InvalidDescriptionException;
import ggp.interpreter.Program;
import ggp.interpreter.Rule;
import ggp.interpreter.Term;
import ggp.interpreter.Token;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/** Revisa un archivo de reglas desde la terminal. */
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
    public static int run(String... args) {
        if (args.length != 1) {
            System.err.println("Uso: java -cp target/classes ggp.Main <archivo.gdl>");
            return USAGE_ERROR;
        }
        try {
            List<Token> tokens = Interpreter.tokenize(readDescription(Path.of(args[0])));
            List<Rule> rules = Interpreter.parse(tokens);
            Program program = Interpreter.validate(rules);
            Game game = Game.load(program);
            long strata = program.strata().values().stream().distinct().count();
            System.out.printf("Descripción válida: %d tokens, %d sentencias; estratos: %d.%n",
                    tokens.size(), rules.size(), strata);
            describe(game);
            return VALID;
        } catch (InvalidDescriptionException | InferenceLimitException e) {
            System.out.println(e.getMessage());
            return REJECTED;
        } catch (NoSuchFileException e) {
            System.err.println("No existe el archivo: " + args[0]);
            return USAGE_ERROR;
        } catch (CharacterCodingException e) {
            System.err.println("El archivo no es texto UTF-8: " + args[0]);
            return USAGE_ERROR;
        } catch (IOException | InvalidPathException e) {
            System.err.println("No se pudo leer el archivo: " + args[0]);
            return USAGE_ERROR;
        }
    }

    /** Muestra quién juega, cómo empieza la partida y qué puede hacer cada jugador. */
    private static void describe(Game game) {
        Position start = game.position(game.initialState());
        System.out.println("Jugadores: " + join(game.roles()));
        System.out.println("Estado inicial: " + join(start.state().fluents()));
        if (start.isTerminal()) {
            System.out.println("La partida termina sin jugar.");
            return;
        }
        for (Term role : game.roles()) {
            System.out.println("Acciones de " + role + ": " + join(start.legalActions(role)));
        }
    }

    private static String join(Collection<Term> terms) {
        return terms.isEmpty() ? "(vacío)" : terms.stream().map(Term::toString).collect(Collectors.joining(" "));
    }

    /** Lee el archivo como UTF-8 y quita la marca inicial (BOM) que agregan algunos editores de Windows. */
    public static String readDescription(Path file) throws IOException {
        String text = Files.readString(file);
        return text.startsWith(BYTE_ORDER_MARK) ? text.substring(BYTE_ORDER_MARK.length()) : text;
    }
}
