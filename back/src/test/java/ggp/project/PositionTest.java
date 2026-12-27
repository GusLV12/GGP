package ggp.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ggp.game.Game;
import ggp.game.IllFormedGameException;
import ggp.game.IllegalActionException;
import ggp.game.Position;
import ggp.game.State;
import ggp.interpreter.Interpreter;
import ggp.interpreter.Rule;
import ggp.interpreter.Term;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** Consultas de una partida (RA-10): acciones legales, sucesor, fin y utilidad. */
class PositionTest {

    /** Tabla «Representación explícita completa» de la resta: 6 transiciones y 2 estados terminales. */
    @Test
    void matchesTheWholeSubtractionTable() throws Exception {
        Game game = GameTest.load(Descriptions.subtraction());
        Set<String> transitions = new TreeSet<>();
        Set<String> results = new TreeSet<>();
        Set<State> seen = new HashSet<>(Set.of(game.initialState()));
        Deque<State> pending = new ArrayDeque<>(seen);
        while (!pending.isEmpty()) {
            Position position = game.position(pending.pop());
            if (position.isTerminal()) {
                results.add(summary(position.state()) + " " + utilities(game, position));
                continue;
            }
            for (List<Term> joint : jointActions(game, position)) {
                State next = position.successor(joint);
                transitions.add(summary(position.state()) + " " + joint + " " + summary(next));
                if (seen.add(next)) {
                    pending.push(next);
                }
            }
        }
        assertEquals(new TreeSet<>(List.of(
                "<3,p1> [(take 1), noop] <2,p2>", "<3,p1> [(take 2), noop] <1,p2>",
                "<2,p2> [noop, (take 1)] <1,p1>", "<2,p2> [noop, (take 2)] <0,p1>",
                "<1,p2> [noop, (take 1)] <0,p1>", "<1,p1> [(take 1), noop] <0,p2>")), transitions);
        assertEquals(new TreeSet<>(List.of("<0,p1> [0, 100]", "<0,p2> [100, 0]")), results);
        assertEquals(6, seen.size());
    }

    /** Estados del Gato que resuelve el capítulo 4: apertura, victoria en diagonal y empate. */
    @Test
    void matchesTheTicTacToeExamples() throws Exception {
        Game game = GameTest.load(Descriptions.ticTacToe());
        Position start = game.position(game.initialState());
        Term x = game.roles().getFirst();
        Term o = game.roles().getLast();
        assertEquals(9, start.legalActions(x).size());
        assertEquals("[noop]", start.legalActions(o).toString());
        assertFalse(start.isTerminal());
        State next = start.successor(terms("(mark 2 2) noop"));
        assertEquals(board("bbb bxb bbb", "o"), next);

        Position victory = game.position(board("xob bxo bbx", "o"));
        assertTrue(victory.isTerminal());
        assertEquals("[100, 0]", utilities(game, victory).toString());
        Position draw = game.position(board("xox xoo oxx", "o"));
        assertTrue(draw.isTerminal());
        assertEquals("[50, 50]", utilities(game, draw).toString());
    }

    /**
     * Partidas al azar del Gato junto a otra versión del juego, escrita con un arreglo y sin GDL. En cada
     * turno deben coincidir las acciones, el tablero, el final y el resultado.
     */
    @Test
    void agreesWithAnIndependentTicTacToe() throws Exception {
        Game game = GameTest.load(Descriptions.ticTacToe());
        Random random = new Random(3);
        int[] results = new int[3];
        for (int match = 0; match < 1_000; match++) {
            char[] cells = "bbbbbbbbb".toCharArray();
            Position position = game.position(game.initialState());
            for (int turn = 0; ; turn++) {
                char player = turn % 2 == 0 ? 'x' : 'o';
                char winner = winner(cells);
                boolean full = new String(cells).indexOf('b') < 0;
                assertEquals(board(new String(cells), String.valueOf(player)), position.state());
                assertEquals(winner != 'b' || full, position.isTerminal());
                if (position.isTerminal()) {
                    List<Integer> expected = winner == 'x' ? List.of(100, 0)
                            : winner == 'o' ? List.of(0, 100) : List.of(50, 50);
                    assertEquals(expected, utilities(game, position));
                    results[expected.getFirst() / 50]++;
                    break;
                }
                List<Integer> free = new ArrayList<>();
                Set<String> expected = new TreeSet<>();
                for (int cell = 0; cell < 9; cell++) {
                    if (cells[cell] == 'b') {
                        free.add(cell);
                        expected.add(mark(cell));
                    }
                }
                assertEquals(expected, GameTest.strings(position.legalActions(game.roles().get(turn % 2))));
                assertEquals("[noop]", position.legalActions(game.roles().get(1 - turn % 2)).toString());
                int chosen = free.get(random.nextInt(free.size()));
                cells[chosen] = player;
                String joint = turn % 2 == 0 ? mark(chosen) + " noop" : "noop " + mark(chosen);
                position = game.position(position.successor(terms(joint)));
            }
        }
        assertTrue(Arrays.stream(results).allMatch(count -> count > 50), Arrays.toString(results));
    }

    /** Un juego sin turnos: los dos eligen a la vez y el resultado depende de ambas acciones. */
    @Test
    void supportsSimultaneousMoves() throws Exception {
        Game game = GameTest.load("""
                (role a) (role b) (init start)
                (beats rock scissors) (beats scissors paper) (beats paper rock)
                (<= (legal ?r ?x) (role ?r) (beats ?x ?y) (true start))
                (<= (next (played ?r ?x)) (does ?r ?x))
                (<= over (true (played ?r ?x)))
                (<= terminal over)
                (<= (goal ?r 100) (true (played ?r ?x)) (true (played ?s ?y)) (beats ?x ?y))
                (<= (goal ?r 0) (true (played ?r ?x)) (true (played ?s ?y)) (beats ?y ?x))
                (<= (goal ?r 50) (role ?r) (true (played a ?x)) (true (played b ?x)))""");
        Position start = game.position(game.initialState());
        assertEquals(9, jointActions(game, start).size());
        assertEquals("[100, 0]", play(game, start, "rock scissors"));
        assertEquals("[0, 100]", play(game, start, "scissors rock"));
        assertEquals("[50, 50]", play(game, start, "paper paper"));
    }

    @Test
    void rejectsIllegalActions() throws Exception {
        Game game = GameTest.load(Descriptions.ticTacToe());
        Position start = game.position(game.initialState());
        assertIllegal("«(mark 4 4)» no es una acción legal de «x»", start, "(mark 4 4) noop");
        assertIllegal("«(mark 1 1)» no es una acción legal de «o»", start, "(mark 2 2) (mark 1 1)");
        assertIllegal("«noop» no es una acción legal de «x»", start, "noop noop");
        assertIllegal("Se esperaba una acción por jugador (2) y se recibieron 1", start, "(mark 1 1)");
        assertIllegal("Se esperaba una acción por jugador (2) y se recibieron 3", start, "(mark 1 1) noop noop");
        Position occupied = game.position(start.successor(terms("(mark 2 2) noop")));
        assertIllegal("«(mark 2 2)» no es una acción legal de «o»", occupied, "noop (mark 2 2)");
        // el tablero lleno todavía da «noop», pero ya no se puede jugar
        Position over = game.position(board("xox xoo oxx", "o"));
        assertIllegal("La partida ya terminó", over, "noop noop");
    }

    /** La utilidad es una función solo si cada jugador tiene un único resultado de 0 a 100 al terminar. */
    @Test
    void reportsGamesWithoutASingleResult() throws Exception {
        assertEquals(100, utility("(goal a 100)"));
        assertEquals(0, utility("(goal a 0)"));
        assertIllFormed("[]", "(goal b 100)");
        assertIllFormed("[0, 100]", "(goal a 0) (goal a 100)");
        for (String value : List.of("101", "-1", "007", "+5", "win", "(s 0)", "99999999999")) {
            assertIllFormed("[" + value + "]", "(goal a " + value + ")");
        }
        Game game = GameTest.load("(role a) (init p) (goal a 100) (<= terminal (true q))");
        Position unfinished = game.position(game.initialState());
        assertThrows(IllegalStateException.class, () -> unfinished.utility(game.roles().getFirst()));
    }

    private static int utility(String goals) throws Exception {
        Game game = GameTest.load("(role a) (role b) (init p) (<= terminal (true p))" + goals);
        return game.position(game.initialState()).utility(game.roles().getFirst());
    }

    private static void assertIllFormed(String found, String goals) {
        IllFormedGameException error = assertThrows(IllFormedGameException.class, () -> utility(goals), goals);
        assertEquals("Al terminar, «a» debe tener un solo resultado entre 0 y 100, y tiene: " + found,
                error.getMessage());
    }

    private static void assertIllegal(String message, Position position, String actions) throws Exception {
        List<Term> joint = terms(actions);
        assertEquals(message,
                assertThrows(IllegalActionException.class, () -> position.successor(joint)).getMessage());
    }

    private static String play(Game game, Position position, String actions) throws Exception {
        Position end = game.position(position.successor(terms(actions)));
        assertTrue(end.isTerminal());
        return utilities(game, end).toString();
    }

    static List<Integer> utilities(Game game, Position position) {
        return game.roles().stream().map(position::utility).toList();
    }

    /** Todas las combinaciones de una acción legal por jugador. */
    static List<List<Term>> jointActions(Game game, Position position) {
        List<List<Term>> joints = List.of(List.of());
        for (Term role : game.roles()) {
            List<List<Term>> longer = new ArrayList<>();
            for (List<Term> joint : joints) {
                for (Term action : position.legalActions(role)) {
                    List<Term> extended = new ArrayList<>(joint);
                    extended.add(action);
                    longer.add(extended);
                }
            }
            joints = longer;
        }
        return joints;
    }

    /** Escribe un estado de la resta como en el reporte: fichas que quedan y quién tiene el turno. */
    private static String summary(State state) {
        List<String> parts = new ArrayList<>(GameTest.strings(state.fluents())); // «control» va antes que «pile»
        assertEquals(2, parts.size());
        return "<" + parts.getLast().replaceAll("\\(pile (.*)\\)", "$1") + ","
                + parts.getFirst().replaceAll("\\(control (.*)\\)", "$1") + ">";
    }

    private static String mark(int cell) {
        return "(mark " + (cell / 3 + 1) + " " + (cell % 3 + 1) + ")";
    }

    private static State board(String rows, String turn) throws Exception {
        String marks = rows.replace(" ", "");
        StringBuilder text = new StringBuilder("(control " + turn + ")");
        for (int cell = 0; cell < marks.length(); cell++) {
            text.append(mark(cell).replace("mark", "cell").replace(")", " " + marks.charAt(cell) + ")"));
        }
        return new State(terms(text.toString()));
    }

    private static char winner(char[] cells) {
        int[][] lines = {{0, 1, 2}, {3, 4, 5}, {6, 7, 8}, {0, 3, 6}, {1, 4, 7}, {2, 5, 8}, {0, 4, 8}, {2, 4, 6}};
        for (int[] line : lines) {
            if (cells[line[0]] != 'b' && cells[line[0]] == cells[line[1]] && cells[line[1]] == cells[line[2]]) {
                return cells[line[0]];
            }
        }
        return 'b';
    }

    /** Lee una lista de términos escritos en GDL. */
    private static List<Term> terms(String text) throws Exception {
        List<Rule> rules = Interpreter.parse(Interpreter.tokenize("(list " + text + ")"));
        return rules.getFirst().head().arguments();
    }
}
