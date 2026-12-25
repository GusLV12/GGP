package ggp.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import ggp.interpreter.InvalidDescriptionException;
import ggp.interpreter.Diagnostic;
import ggp.interpreter.Interpreter;
import ggp.interpreter.Token;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

/**
 * RA-01: segmentar en tokens o rechazar con línea y columna.
 *
 * <p>La referencia son las expresiones regulares de la tabla de categorías léxicas del capítulo 4,
 * escritas aquí tal cual; el analizador recorre el texto a mano y no las usa.
 */
class LexerTest {
    private static final String NAME = "[!-~&&[^();?]]+";
    private static final Pattern CATEGORIES = Pattern.compile(
            "(?<open>\\()|(?<close>\\))|(?<id>" + NAME + ")|(?<var>\\?" + NAME + ")"
                    + "|;[ -~\\t]*|[ \\t\\n]+");

    /** Tokens «tipo texto línea:columna» o, si no hay segmentación, el lugar donde se detiene. */
    private static List<String> expected(String text) {
        List<String> result = new ArrayList<>();
        Matcher m = CATEGORIES.matcher(text);
        int i = 0;
        while (i < text.length()) {
            if (!m.region(i, text.length()).lookingAt()) {
                return List.of("error " + place(text, i));
            }
            for (var pair : List.of("open OPEN_PAREN", "close CLOSE_PAREN", "id IDENTIFIER", "var VARIABLE")) {
                String[] p = pair.split(" ");
                if (m.group(p[0]) != null) {
                    result.add(p[1] + " " + m.group() + " " + place(text, i));
                }
            }
            i = m.end();
        }
        return result;
    }

    private static String place(String text, int i) {
        String before = text.substring(0, i);
        return (before.split("\n", -1).length) + ":" + (i - before.lastIndexOf('\n'));
    }

    private static List<String> actual(String text) {
        try {
            return Interpreter.tokenize(text).stream()
                    .map(t -> t.type() + " " + t.text() + " " + t.line() + ":" + t.column()).toList();
        } catch (InvalidDescriptionException e) {
            assertEquals(Diagnostic.Level.LEXICAL, e.diagnostic().level());
            return List.of("error " + e.diagnostic().line() + ":" + e.diagnostic().column());
        }
    }

    @Test
    void matchesTheTableForEveryShortText() {
        String alphabet = "a<(); ?\n\tñ";
        int cases = 0;
        for (int length = 0; length <= 6; length++) {
            int[] indexes = new int[length];
            boolean hasMore = true;
            while (hasMore) {
                StringBuilder s = new StringBuilder();
                for (int x : indexes) {
                    s.append(alphabet.charAt(x));
                }
                assertEquals(expected(s.toString()), actual(s.toString()), () -> "cadena: «" + s + "»");
                cases++;
                int k = length - 1;
                while (k >= 0 && ++indexes[k] == alphabet.length()) {
                    indexes[k--] = 0;
                }
                hasMore = k >= 0;
            }
        }
        assertEquals(1_111_111, cases); // 10^0 + 10^1 + … + 10^6
    }

    @Test
    void classifiesEveryCharacter() {
        for (char c = 0; c < 0x250; c++) {
            if (c != '\r') {
                String s = "x" + c + "y";
                assertEquals(expected(s), actual(s), "carácter " + (int) c);
                assertEquals(expected(";" + s), actual(";" + s), "en un comentario, carácter " + (int) c);
            }
        }
    }

    /** Casos escritos a mano, legibles sin saber Java: entrada, tokens, categorías y posiciones. */
    @TestFactory
    Stream<DynamicTest> expectedCases() throws IOException {
        return Files.readAllLines(Path.of("src/test/resources/lexer-cases.txt")).stream()
                .filter(l -> l.contains(" => ") && !l.startsWith("#"))
                .map(l -> l.split("\\s+=> ?", 2))
                .map(c -> dynamicTest(c[0], () -> assertEquals(c[1].strip(), summarize(c[0].translateEscapes()))));
    }

    private static String summarize(String text) {
        try {
            List<Token> t = Interpreter.tokenize(text);
            String texts = t.stream().map(x -> x.text().replace("\\", "\\\\")).collect(Collectors.joining(" "));
            String types = t.stream().map(x -> x.type().name().substring(0, 1)).collect(Collectors.joining(" "));
            String places = t.stream().map(x -> x.line() + ":" + x.column()).collect(Collectors.joining(" "));
            return t.isEmpty() ? "| |" : texts + " | " + types + " | " + places;
        } catch (InvalidDescriptionException e) {
            return "ERROR " + e.diagnostic().line() + ":" + e.diagnostic().column();
        }
    }

    @Test
    void splitsTheReportExampleIntoTwelveTokens() throws InvalidDescriptionException {
        List<Token> tokens = Interpreter.tokenize("(<= (legal ?p noop) ; turno ajeno\n    (role ?p))");
        assertEquals("( <= ( legal ?p noop ) ( role ?p ) )",
                tokens.stream().map(Token::text).collect(Collectors.joining(" ")));
        assertEquals(12, tokens.size());
    }

    @Test
    void matchesTheTableForWholeFiles() throws Exception {
        for (String text : List.of(Descriptions.ticTacToe(), Descriptions.subtraction())) {
            assertEquals(expected(text), actual(text));
        }
    }

    @Test
    void countsAWindowsLineBreakOnce() throws Exception {
        assertEquals(actual(Descriptions.ticTacToe()), actual(Descriptions.ticTacToe().replace("\n", "\r\n")));
        assertEquals(List.of("error 1:2"), actual("a\rb"));
    }

    @Test
    void rejectsAccentsEvenInComments() {
        assertEquals(List.of("error 1:7"), actual("; acción\n(role x)"));
        assertEquals(List.of("error 2:8"), actual("; accion\n(role año)"));
    }

    @Test
    void explainsWhatIsWrong() {
        assertTrue(message("(role ? x)").contains("Falta el nombre de la variable"));
        assertTrue(message("(role año)").contains("«ñ» (U+00F1)"));
        assertTrue(message("(role \u0007)").contains("(U+0007)"));
    }

    private static String message(String text) {
        return assertThrows(InvalidDescriptionException.class, () -> Interpreter.tokenize(text)).diagnostic().message();
    }
}
