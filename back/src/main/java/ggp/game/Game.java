package ggp.game;

import ggp.inference.InferenceEngine;
import ggp.inference.Model;
import ggp.interpreter.Atom;
import ggp.interpreter.Diagnostic;
import ggp.interpreter.InvalidDescriptionException;
import ggp.interpreter.Program;
import ggp.interpreter.Term;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Lo que no cambia durante una partida: jugadores, estado inicial y, si la descripción los declara, los
 * fluents y las acciones posibles. Se calcula una sola vez, al cargar el juego.
 */
public final class Game {
    private final InferenceEngine engine;
    private final List<Term> roles;
    private final State initialState;
    private final Set<Term> fluents;
    private final Map<Term, Set<Term>> actions = new LinkedHashMap<>();

    private Game(InferenceEngine engine) {
        this.engine = engine;
        Model fixed = engine.fixedModel();
        roles = fixed.factsOf("role").stream().map(fact -> fact.arguments().getFirst()).toList();
        initialState = new State(firstArguments(fixed, "init"));
        fluents = firstArguments(fixed, "base");
        for (Atom input : fixed.factsOf("input")) {
            actions.computeIfAbsent(input.arguments().getFirst(), role -> new LinkedHashSet<>())
                    .add(input.arguments().getLast());
        }
    }

    /**
     * Prepara un juego a partir de su descripción.
     *
     * @throws InvalidDescriptionException si no tiene jugadores
     * @throws ggp.inference.InferenceLimitException si sus reglas generan demasiados hechos
     */
    public static Game load(Program program) throws InvalidDescriptionException {
        Game game = new Game(new InferenceEngine(program));
        if (game.roles.isEmpty()) {
            throw new InvalidDescriptionException(new Diagnostic(Diagnostic.Level.SEMANTIC,
                    "El juego no tiene jugadores: falta declararlos con «role»", 1, 1));
        }
        return game;
    }

    private static Set<Term> firstArguments(Model model, String relation) {
        Set<Term> terms = new LinkedHashSet<>();
        model.factsOf(relation).forEach(fact -> terms.add(fact.arguments().getFirst()));
        return Collections.unmodifiableSet(terms);
    }

    /** Jugadores, en el orden en que se declaran. */
    public List<Term> roles() {
        return roles;
    }

    public State initialState() {
        return initialState;
    }

    /**
     * Aplica las reglas a un estado para saber qué se puede hacer en él.
     *
     * @throws ggp.inference.InferenceLimitException si sus reglas generan demasiados hechos
     */
    public Position position(State state) {
        return new Position(engine, roles, state);
    }

    /** Fluents declarados con {@code base}; vacío si la descripción no los declara. */
    public Set<Term> fluents() {
        return fluents;
    }

    /** Acciones que {@code input} declara para un jugador; vacío si no declara ninguna. */
    public Set<Term> actions(Term role) {
        return Collections.unmodifiableSet(actions.getOrDefault(role, Set.of()));
    }
}
