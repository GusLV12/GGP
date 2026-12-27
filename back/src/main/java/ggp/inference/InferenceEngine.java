package ggp.inference;

import ggp.interpreter.Atom;
import ggp.interpreter.Literal;
import ggp.interpreter.Program;
import ggp.interpreter.Rule;
import ggp.interpreter.Term;
import ggp.interpreter.Token;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Calcula el modelo estándar de una descripción. Parte de los hechos conocidos, aplica las reglas y repite
 * con lo que va deduciendo hasta que no sale nada nuevo.
 *
 * <p>Avanza por estratos: cuando una regla pregunta si algo <em>no</em> se cumple, la relación consultada
 * pertenece a un estrato anterior y ya está completa. Gracias a la validación, el cálculo siempre termina.
 */
public final class InferenceEngine {
    private static final Token TRUE = new Token(Token.Type.IDENTIFIER, "true", 1, 1);
    private static final Token DOES = new Token(Token.Type.IDENTIFIER, "does", 1, 1);

    /** Lo que se cumple siempre, sin importar el estado ni las jugadas, como {@code (role x)}. */
    private final Model fixed = new Model();

    /** Reglas que dependen del estado, pero no de las jugadas: quién puede hacer qué y si la partida terminó. */
    private final RuleLayer stateRules;

    /** Reglas que dependen de las jugadas: el estado siguiente. */
    private final RuleLayer moveRules;

    /**
     * Prepara las reglas para consultarlas muchas veces y calcula de una vez lo que no cambia.
     *
     * @throws InferenceLimitException si una regla tiene demasiadas condiciones o se generan demasiados hechos
     */
    public InferenceEngine(Program program) {
        Map<String, List<String>> consultedBy = consultedBy(program.rules());
        Set<String> dependOnMoves = dependentsOf(DOES.text(), consultedBy);
        Set<String> dependOnState = dependentsOf(TRUE.text(), consultedBy);
        List<Rule> forFixed = new ArrayList<>();
        List<Rule> forState = new ArrayList<>();
        List<Rule> forMoves = new ArrayList<>();
        for (Rule rule : program.rules()) {
            String head = rule.head().name().text();
            if (dependOnMoves.contains(head)) {
                forMoves.add(rule);
            } else if (dependOnState.contains(head)) {
                forState.add(rule);
            } else {
                forFixed.add(rule);
            }
        }
        stateRules = new RuleLayer(forState, program.strata());
        moveRules = new RuleLayer(forMoves, program.strata());
        new RuleLayer(forFixed, program.strata()).complete(fixed);
    }

    /** Para cada relación, las conclusiones de las reglas que la consultan. */
    private static Map<String, List<String>> consultedBy(List<Rule> rules) {
        Map<String, List<String>> consultedBy = new HashMap<>();
        for (Rule rule : rules) {
            for (Literal literal : rule.body()) {
                Atom atom = switch (literal) {
                    case Literal.Positive positive -> positive.atom();
                    case Literal.Negative negative -> negative.atom();
                    default -> null;
                };
                if (atom != null) {
                    consultedBy.computeIfAbsent(atom.name().text(), name -> new ArrayList<>())
                            .add(rule.head().name().text());
                }
            }
        }
        return consultedBy;
    }

    /** Relaciones que dependen de otra, directamente o a través de las demás. */
    private static Set<String> dependentsOf(String relation, Map<String, List<String>> consultedBy) {
        Set<String> dependents = new HashSet<>();
        Deque<String> pending = new ArrayDeque<>(List.of(relation));
        while (!pending.isEmpty()) {
            for (String head : consultedBy.getOrDefault(pending.pop(), List.of())) {
                if (dependents.add(head)) {
                    pending.push(head);
                }
            }
        }
        return dependents;
    }

    /** Hechos que se cumplen siempre: no dependen del estado ni de las jugadas. */
    public Model fixedModel() {
        return fixed;
    }

    /**
     * Deduce todo lo que se cumple en un estado antes de que alguien juegue.
     *
     * @param fluents contenido del estado, sin variables
     * @throws InferenceLimitException si las reglas generan demasiados hechos o términos demasiado anidados
     */
    public Model inferState(Collection<Term> fluents) {
        Model model = new Model(fixed);
        fluents.forEach(fluent -> model.add(new Atom(TRUE, List.of(fluent))));
        stateRules.complete(model);
        return model;
    }

    /**
     * Agrega lo que se cumple cuando los jugadores eligen sus acciones. No cambia el modelo del estado, así que
     * sirve para probar varias jugadas desde el mismo.
     *
     * @param stateModel resultado de {@link #inferState}
     * @param actions acción que elige cada jugador
     * @throws InferenceLimitException si las reglas generan demasiados hechos o términos demasiado anidados
     */
    public Model inferMoves(Model stateModel, Map<Term, Term> actions) {
        Model model = new Model(stateModel);
        actions.forEach((role, action) -> model.add(new Atom(DOES, List.of(role, action))));
        moveRules.complete(model);
        return model;
    }
}
