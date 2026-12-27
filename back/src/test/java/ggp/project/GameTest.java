package ggp.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ggp.game.Game;
import ggp.game.State;
import ggp.inference.InferenceLimitException;
import ggp.interpreter.Diagnostic;
import ggp.interpreter.InvalidDescriptionException;
import ggp.interpreter.Term;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Carga de un juego (RA-09): roles, estado inicial y dominios, leídos del modelo sin entradas. */
class GameTest {

    @Test
    void loadsSubtraction() throws Exception {
        Game game = load(Descriptions.subtraction());
        assertEquals("[p1, p2]", game.roles().toString());
        assertEquals(Set.of("(pile 3)", "(control p1)"), strings(game.initialState().fluents()));
        // no declara «base» ni «input»
        assertEquals(Set.of(), game.fluents());
        assertEquals(Set.of(), game.actions(game.roles().getFirst()));
    }

    /** Ecuación del estado inicial del Gato y su universo: 29 fluents y 10 acciones por rol. */
    @Test
    void loadsTicTacToe() throws Exception {
        Game game = load(Descriptions.ticTacToe());
        assertEquals("[x, o]", game.roles().toString());
        assertEquals(Set.of("(control x)", "(cell 1 1 b)", "(cell 1 2 b)", "(cell 1 3 b)", "(cell 2 1 b)",
                "(cell 2 2 b)", "(cell 2 3 b)", "(cell 3 1 b)", "(cell 3 2 b)", "(cell 3 3 b)"),
                strings(game.initialState().fluents()));
        assertEquals(29, game.fluents().size());
        assertTrue(game.fluents().containsAll(game.initialState().fluents()));
        for (Term role : game.roles()) {
            assertEquals(Set.of("noop", "(mark 1 1)", "(mark 1 2)", "(mark 1 3)", "(mark 2 1)", "(mark 2 2)",
                    "(mark 2 3)", "(mark 3 1)", "(mark 3 2)", "(mark 3 3)"), strings(game.actions(role)));
        }
    }

    @Test
    void loadsRastro() throws Exception {
        Game game = load(Descriptions.rastro());
        assertEquals("[rojo, azul]", game.roles().toString());
        assertEquals(Set.of("(en rojo 1 1)", "(en azul 4 4)", "(control rojo)"),
                strings(game.initialState().fluents()));
        assertEquals(50, game.fluents().size());
        assertEquals(17, game.actions(game.roles().getFirst()).size());
    }

    /** «init» también puede deducirse con reglas, incluso si consultan otras o niegan. */
    @Test
    void derivesTheInitialStateFromRules() throws Exception {
        Game game = load("""
                (role a) (n 1) (n 2) (n 3) (busy 2)
                (<= (init (free ?x)) (n ?x) (not (busy ?x)))
                (<= (init (turn ?r)) (role ?r))
                (<= (init (wrong ?x)) (n ?x) idle)
                (<= idle (role b))""");
        assertEquals(Set.of("(free 1)", "(free 3)", "(turn a)"), strings(game.initialState().fluents()));
    }

    /** El capítulo 3 exige al menos un rol. */
    @Test
    void rejectsGamesWithoutRoles() {
        for (String text : List.of("", "(init a)", "(<= (legal ?r noop) (role ?r))")) {
            InvalidDescriptionException error = assertThrows(InvalidDescriptionException.class, () -> load(text));
            assertEquals(Diagnostic.Level.SEMANTIC, error.diagnostic().level());
            assertEquals("Semántico (línea 1, columna 1): El juego no tiene jugadores: falta declararlos con «role»",
                    error.getMessage());
        }
    }

    @Test
    void reportsLimitsWhileLoading() {
        String digits = "(role a) (d 0) (d 1) (d 2) (d 3) (d 4) (d 5) (d 6) (d 7) (d 8) (d 9)\n";
        assertThrows(InferenceLimitException.class, () -> load(digits + "(<= (init (p ?a ?b ?c ?d ?e ?f ?g))"
                + " (d ?a) (d ?b) (d ?c) (d ?d) (d ?e) (d ?f) (d ?g))"));
    }

    /** Dos estados con los mismos fluents son el mismo, sin importar el orden; nadie puede cambiarlos. */
    @Test
    void comparesStatesByTheirFluents() throws Exception {
        Game first = load("(role a) (init p) (init (q 1))");
        Game second = load("(role a) (init (q 1)) (init p) (init p)");
        assertEquals(first.initialState(), second.initialState());
        assertEquals(first.initialState().hashCode(), second.initialState().hashCode());
        assertTrue(first.initialState().contains(second.initialState().fluents().iterator().next()));
        // «Aa» y «BB» tienen el mismo código hash en Java, pero son estados distintos
        State state = load("(role a) (init Aa)").initialState();
        State collision = load("(role a) (init BB)").initialState();
        assertEquals(state.hashCode(), collision.hashCode());
        assertNotEquals(state, collision);
        assertThrows(UnsupportedOperationException.class, () -> state.fluents().clear());
        assertThrows(UnsupportedOperationException.class, () -> first.roles().clear());
    }

    /**
     * Estados distintos deben tener casi siempre códigos hash distintos: de eso depende la velocidad de las
     * tablas donde la búsqueda guarda lo que ya visitó. Se prueban los 19 683 tableros de 3 × 3.
     */
    @Test
    void spreadsStateHashes() throws Exception {
        List<Term> cells = List.copyOf(load(Descriptions.ticTacToe()).fluents().stream()
                .filter(fluent -> fluent.toString().startsWith("(cell")).toList());
        assertEquals(27, cells.size());
        Set<Integer> hashes = new HashSet<>();
        for (int board = 0; board < 19_683; board++) {
            List<Term> fluents = new ArrayList<>();
            for (int cell = 0, rest = board; cell < 9; cell++, rest /= 3) {
                fluents.add(cells.get(3 * cell + rest % 3));
            }
            hashes.add(new State(fluents).hashCode());
        }
        assertTrue(hashes.size() > 19_500, hashes.size() + " códigos distintos");
    }

    static Game load(String text) throws InvalidDescriptionException {
        return Game.load(Validation.validate(text));
    }

    static Set<String> strings(Collection<Term> terms) {
        return terms.stream().map(Term::toString).collect(Collectors.toCollection(TreeSet::new));
    }
}
