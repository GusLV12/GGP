package ggp.interpreter;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** Recorridos de una regla que comparten las comprobaciones de la validación. */
final class RuleInspector {
    /** Recibe cada átomo del cuerpo e indica si está negado. */
    @FunctionalInterface
    interface AtomVisitor {
        void visit(Atom atom, boolean negated);
    }

    private RuleInspector() {
    }

    /** Visita los átomos del cuerpo en el orden del archivo, también los que están dentro de un {@code or}. */
    static void visitAtoms(List<Literal> body, AtomVisitor visitor) {
        for (Literal literal : body) {
            switch (literal) {
                case Literal.Positive positive -> visitor.visit(positive.atom(), false);
                case Literal.Negative negative -> visitor.visit(negative.atom(), true);
                case Literal.Distinct distinct -> { } // compara términos; no consulta ninguna relación
                case Literal.Disjunction disjunction -> visitAtoms(disjunction.alternatives(), visitor);
            }
        }
    }

    /** Agrega las variables de los términos con el primer lugar donde aparecen. */
    static void collectVariables(List<Term> terms, Map<String, Token> variables) {
        for (Term term : terms) {
            switch (term) {
                case Term.Variable variable -> variables.putIfAbsent(variable.name().text(), variable.name());
                case Term.Constant constant -> { }
                case Term.Function function -> collectVariables(function.arguments(), variables);
            }
        }
    }

    /**
     * Variables que siempre toman su valor de alguna condición positiva.
     *
     * <p>Con un {@code or}, la variable debe estar en todas las alternativas, porque cada una será una regla
     * distinta. Por eso no hace falta separarlas antes de revisar.
     *
     * @param isSource indica qué átomos positivos cuentan como origen de un valor
     */
    static Set<String> boundVariables(List<Literal> body, Predicate<Atom> isSource) {
        Set<String> bound = new HashSet<>();
        for (Literal literal : body) {
            bound.addAll(variablesBoundBy(literal, isSource));
        }
        return bound;
    }

    private static Set<String> variablesBoundBy(Literal literal, Predicate<Atom> isSource) {
        return switch (literal) {
            case Literal.Positive positive when isSource.test(positive.atom()) -> variablesOf(positive.atom());
            case Literal.Disjunction disjunction -> {
                List<Literal> alternatives = disjunction.alternatives();
                Set<String> common = new HashSet<>(variablesBoundBy(alternatives.getFirst(), isSource));
                for (Literal alternative : alternatives.subList(1, alternatives.size())) {
                    common.retainAll(variablesBoundBy(alternative, isSource));
                }
                yield common;
            }
            case Literal.Positive ignored -> Set.of();
            case Literal.Negative ignored -> Set.of();
            case Literal.Distinct ignored -> Set.of();
        };
    }

    private static Set<String> variablesOf(Atom atom) {
        Map<String, Token> variables = new LinkedHashMap<>();
        collectVariables(atom.arguments(), variables);
        return variables.keySet();
    }
}
