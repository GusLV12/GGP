package ggp.inference;

import ggp.interpreter.Atom;
import ggp.interpreter.Literal;
import ggp.interpreter.Program;
import ggp.interpreter.Rule;
import ggp.interpreter.Term;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Calcula el modelo estándar de una descripción. Parte de los hechos conocidos, aplica las reglas y repite
 * con lo que va deduciendo hasta que no sale nada nuevo.
 *
 * <p>Avanza por estratos: cuando una regla pregunta si algo <em>no</em> se cumple, la relación consultada
 * pertenece a un estrato anterior y ya está completa. Gracias a la validación, el cálculo siempre termina.
 */
public final class InferenceEngine {
    /** Tope de hechos por consulta. Cada uno ocupa cientos de bytes; más de esto podría agotar la memoria. */
    private static final int MAX_FACTS = 1_000_000;

    /** Tope de condiciones por regla: cada una es una llamada más en la búsqueda y la pila es limitada. */
    private static final int MAX_CONDITIONS = 1_000;

    /** Tope de términos anidados, por la misma razón. Lo alcanza un contador como (s (s 0)) que nunca para. */
    private static final int MAX_DEPTH = 1_000;

    /** Hechos que la descripción da directamente, como {@code (role x)}: se cumplen siempre. */
    private final List<Atom> facts = new ArrayList<>();

    /** Reglas con condiciones de cada estrato, del primero al último. */
    private final Collection<List<Rule>> strata;

    /**
     * Copias de las reglas por relación consultada: cada una empieza por una condición sobre esa relación.
     * Sirven para continuar solo a partir de los hechos nuevos.
     */
    private final Map<String, List<Rule>> rulesByFirstCondition = new HashMap<>();

    /**
     * Prepara las reglas para consultarlas muchas veces.
     *
     * @throws InferenceLimitException si una regla tiene demasiadas condiciones
     */
    public InferenceEngine(Program program) {
        Map<Integer, List<Rule>> byStratum = new TreeMap<>();
        for (Rule rule : program.rules()) {
            if (rule.body().isEmpty()) {
                facts.add(rule.head());
                continue;
            }
            if (rule.body().size() > MAX_CONDITIONS) {
                throw new InferenceLimitException("La regla de la línea " + rule.head().name().line()
                        + " tiene más de " + MAX_CONDITIONS + " condiciones");
            }
            Rule ordered = withChecksLast(rule);
            int stratum = program.strata().get(rule.head().name().text());
            byStratum.computeIfAbsent(stratum, key -> new ArrayList<>()).add(ordered);
            addRecursiveVersions(ordered, stratum, program.strata());
        }
        strata = byStratum.values();
    }

    /**
     * Pone al final las condiciones {@code not} y {@code distinct}: solo comprueban valores, así que antes las
     * condiciones positivas deben haber dado uno a cada variable.
     */
    private static Rule withChecksLast(Rule rule) {
        List<Literal> ordered = new ArrayList<>(rule.body().size());
        rule.body().stream().filter(Literal.Positive.class::isInstance).forEach(ordered::add);
        rule.body().stream().filter(literal -> !(literal instanceof Literal.Positive)).forEach(ordered::add);
        return new Rule(rule.head(), ordered);
    }

    /** Solo hacen falta para las relaciones del mismo estrato: las anteriores ya no cambian. */
    private void addRecursiveVersions(Rule rule, int stratum, Map<String, Integer> strata) {
        for (int i = 0; i < rule.body().size(); i++) {
            if (rule.body().get(i) instanceof Literal.Positive positive
                    && strata.get(positive.atom().name().text()) == stratum) {
                List<Literal> body = new ArrayList<>(rule.body());
                body.addFirst(body.remove(i));
                rulesByFirstCondition.computeIfAbsent(positive.atom().name().text(), name -> new ArrayList<>())
                        .add(new Rule(rule.head(), body));
            }
        }
    }

    /**
     * Deduce todo lo que se sigue de las reglas y de los hechos dados.
     *
     * @param input hechos sin variables, normalmente {@code true} para el estado y {@code does} para las jugadas
     * @throws InferenceLimitException si las reglas generan demasiados hechos o términos demasiado anidados
     */
    public Model infer(Collection<Atom> input) {
        Model model = new Model();
        facts.forEach(model::add);
        input.forEach(model::add);
        for (List<Rule> rules : strata) {
            completeStratum(rules, model);
        }
        return model;
    }

    /**
     * Aplica las reglas de un estrato por rondas. La primera usa todo lo conocido; las siguientes, solo
     * combinaciones con algún hecho de la ronda anterior, porque las demás ya se probaron.
     */
    private void completeStratum(List<Rule> rules, Model model) {
        Map<String, List<Atom>> recent = new LinkedHashMap<>();
        for (Rule rule : rules) {
            applyRule(rule, candidates(rule, 0, model), model, recent);
        }
        while (!recent.isEmpty()) {
            Map<String, List<Atom>> next = new LinkedHashMap<>();
            recent.forEach((relation, newFacts) -> {
                for (Rule rule : rulesByFirstCondition.getOrDefault(relation, List.of())) {
                    applyRule(rule, newFacts, model, next);
                }
            });
            recent = next;
        }
    }

    /** Hechos que podrían cumplir una condición positiva; las demás condiciones no recorren hechos. */
    private static Collection<Atom> candidates(Rule rule, int index, Model model) {
        return index < rule.body().size() && rule.body().get(index) instanceof Literal.Positive positive
                ? model.factsOf(positive.atom().name().text())
                : List.of();
    }

    /**
     * Agrega al modelo y a {@code recent} lo que deduce una regla.
     *
     * @param firstFacts hechos con los que se prueba la primera condición; las demás usan el modelo completo
     */
    private static void applyRule(Rule rule, Collection<Atom> firstFacts, Model model,
            Map<String, List<Atom>> recent) {
        // Se reúnen aparte porque la regla puede estar recorriendo la misma relación a la que agrega.
        Set<Atom> derived = new LinkedHashSet<>();
        new Derivation(rule, model, derived).from(0, firstFacts);
        for (Atom fact : derived) {
            model.add(fact);
            recent.computeIfAbsent(fact.name().text(), name -> new ArrayList<>()).add(fact);
        }
    }

    /** Búsqueda de todas las formas de cumplir una regla. */
    private record Derivation(Rule rule, Model model, Set<Atom> derived, Bindings bindings) {

        Derivation(Rule rule, Model model, Set<Atom> derived) {
            this(rule, model, derived, new Bindings());
        }

        private void continueFrom(int index) {
            from(index, candidates(rule, index, model));
        }

        /**
         * Comprueba las condiciones a partir de {@code index}; si se cumplen todas, anota la conclusión.
         *
         * @param candidates hechos con los que se prueba esta condición, si es positiva
         */
        void from(int index, Collection<Atom> candidates) {
            if (index == rule.body().size()) {
                conclude();
                return;
            }
            switch (rule.body().get(index)) {
                case Literal.Positive positive -> {
                    int mark = bindings.mark();
                    for (Atom fact : candidates) {
                        if (bindings.match(positive.atom(), fact)) {
                            continueFrom(index + 1);
                        }
                        bindings.undoTo(mark);
                    }
                }
                case Literal.Negative negative -> {
                    if (!model.contains(bindings.apply(negative.atom()))) {
                        continueFrom(index + 1);
                    }
                }
                case Literal.Distinct distinct -> {
                    if (!bindings.apply(distinct.left()).equals(bindings.apply(distinct.right()))) {
                        continueFrom(index + 1);
                    }
                }
                case Literal.Disjunction disjunction ->
                        throw new IllegalArgumentException("La validación debe separar los «or»: " + disjunction);
            }
        }

        private void conclude() {
            Atom fact = bindings.apply(rule.head());
            if (model.contains(fact) || !derived.add(fact)) {
                return;
            }
            if (model.size() + derived.size() > MAX_FACTS) {
                throw new InferenceLimitException(
                        "Las reglas generan más de " + MAX_FACTS + " hechos en una sola consulta");
            }
            if (depth(fact.arguments()) > MAX_DEPTH) {
                throw new InferenceLimitException("Las reglas de «" + fact.name().text()
                        + "» generan términos con más de " + MAX_DEPTH + " niveles");
            }
        }

        /** Niveles de anidamiento: 0 en una constante, 1 en {@code (s 0)}, 2 en {@code (s (s 0))}. */
        private static int depth(List<Term> terms) {
            int deepest = 0;
            for (Term term : terms) {
                if (term instanceof Term.Function function) {
                    deepest = Math.max(deepest, 1 + depth(function.arguments()));
                }
            }
            return deepest;
        }
    }
}
