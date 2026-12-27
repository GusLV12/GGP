package ggp.game;

import ggp.inference.InferenceEngine;
import ggp.inference.Model;
import ggp.interpreter.Atom;
import ggp.interpreter.Term;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Un estado junto con todo lo que las reglas dicen de él: qué puede hacer cada jugador, si la partida terminó
 * y a qué estado lleva cada jugada. Se obtiene con {@link Game#position}.
 *
 * <p>Las reglas se aplican una vez al crearla y todas las consultas leen ese resultado.
 */
public final class Position {
    /** Enteros de 0 a 100 escritos sin signo ni ceros de más, como los define el lenguaje. */
    private static final Pattern UTILITY = Pattern.compile("100|[1-9]?[0-9]");

    private final InferenceEngine engine;
    private final List<Term> roles;
    private final State state;
    private final Model model;

    Position(InferenceEngine engine, List<Term> roles, State state) {
        this.engine = engine;
        this.roles = roles;
        this.state = state;
        this.model = engine.inferState(state.fluents());
    }

    public State state() {
        return state;
    }

    public boolean isTerminal() {
        return !model.factsOf("terminal").isEmpty();
    }

    /** Acciones que un jugador puede elegir; vacío si las reglas no le dan ninguna. */
    public List<Term> legalActions(Term role) {
        return secondArguments("legal", role);
    }

    /**
     * Estado al que se llega cuando todos los jugadores actúan a la vez.
     *
     * @param actions una acción por jugador, en el orden de {@link Game#roles}
     * @throws IllegalActionException si la partida ya terminó o alguna acción no es legal
     */
    public State successor(List<Term> actions) {
        if (isTerminal()) {
            throw new IllegalActionException("La partida ya terminó");
        }
        if (actions.size() != roles.size()) {
            throw new IllegalActionException("Se esperaba una acción por jugador (" + roles.size()
                    + ") y se recibieron " + actions.size());
        }
        Map<Term, Term> actionByRole = new LinkedHashMap<>();
        for (int i = 0; i < roles.size(); i++) {
            Term role = roles.get(i);
            if (!legalActions(role).contains(actions.get(i))) {
                throw new IllegalActionException("«" + actions.get(i) + "» no es una acción legal de «" + role + "»");
            }
            actionByRole.put(role, actions.get(i));
        }
        List<Term> next = new ArrayList<>();
        engine.inferMoves(model, actionByRole).factsOf("next").forEach(fact -> next.add(fact.arguments().getFirst()));
        return new State(next);
    }

    /**
     * Resultado de un jugador al terminar la partida, de 0 a 100.
     *
     * @throws IllegalStateException si la partida no ha terminado
     * @throws IllFormedGameException si las reglas no le dan exactamente un resultado válido
     */
    public int utility(Term role) {
        if (!isTerminal()) {
            throw new IllegalStateException("La partida no ha terminado");
        }
        List<Term> goals = secondArguments("goal", role);
        if (goals.size() != 1 || !UTILITY.matcher(goals.getFirst().toString()).matches()) {
            throw new IllFormedGameException("Al terminar, «" + role
                    + "» debe tener un solo resultado entre 0 y 100, y tiene: " + goals);
        }
        return Integer.parseInt(goals.getFirst().toString());
    }

    /** En {@code legal} y {@code goal} el primer argumento es el jugador y el segundo, lo que se busca. */
    private List<Term> secondArguments(String relation, Term role) {
        List<Term> found = new ArrayList<>();
        for (Atom fact : model.factsOf(relation)) {
            if (fact.arguments().getFirst().equals(role)) {
                found.add(fact.arguments().getLast());
            }
        }
        return found;
    }
}
