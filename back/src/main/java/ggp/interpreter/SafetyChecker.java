package ggp.interpreter;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Comprueba que cada variable tenga de dónde tomar su valor (RA-05, regla segura del capítulo 4).
 *
 * <p>Solo una condición positiva da valores: {@code (role ?p)} se compara con hechos que existen y son
 * finitos. Una negación o un {@code distinct} solo descartan valores. Si una variable de la conclusión, de
 * una negación o de un {@code distinct} no está en ninguna condición positiva, la regla tendría infinitos
 * resultados.
 *
 * <p>Con un {@code or}, la variable debe tomar su valor en todas las alternativas, porque cada una será una
 * regla distinta. Por eso se puede revisar antes de separarlas.
 */
final class SafetyChecker {
    /** Variables que necesitan un valor, con el primer lugar donde aparecen. */
    private final Map<String, Token> needed = new LinkedHashMap<>();
    /** Variables que siempre reciben un valor. */
    private final Set<String> bound = new HashSet<>();
    /** Variables que reciben un valor en al menos una alternativa de algún {@code or}. */
    private final Set<String> partiallyBound = new HashSet<>();

    private SafetyChecker() {
    }

    static List<Diagnostic> check(List<Rule> rules) {
        List<Diagnostic> diagnostics = new ArrayList<>();
        for (Rule rule : rules) {
            SafetyChecker checker = new SafetyChecker(); // las variables solo valen dentro de su regla
            checker.visitRule(rule);
            diagnostics.addAll(checker.unboundVariables());
        }
        return diagnostics;
    }

    private void visitRule(Rule rule) {
        need(rule.head().arguments());
        for (Literal literal : rule.body()) {
            bound.addAll(visitLiteral(literal));
        }
    }

    /** Anota las variables que el literal necesita y devuelve aquellas a las que siempre da valor. */
    private Set<String> visitLiteral(Literal literal) {
        return switch (literal) {
            case Literal.Positive positive -> {
                Map<String, Token> variables = new LinkedHashMap<>();
                collectVariables(positive.atom().arguments(), variables);
                yield variables.keySet();
            }
            case Literal.Negative negative -> {
                need(negative.atom().arguments());
                yield Set.of();
            }
            case Literal.Distinct distinct -> {
                need(List.of(distinct.left(), distinct.right()));
                yield Set.of();
            }
            case Literal.Disjunction disjunction -> visitDisjunction(disjunction);
        };
    }

    /** Un {@code or} solo asegura el valor de las variables que están en todas sus alternativas. */
    private Set<String> visitDisjunction(Literal.Disjunction disjunction) {
        Set<String> common = null;
        for (Literal alternative : disjunction.alternatives()) {
            Set<String> values = visitLiteral(alternative);
            partiallyBound.addAll(values);
            if (common == null) {
                common = new HashSet<>(values);
            } else {
                common.retainAll(values);
            }
        }
        return common == null ? Set.of() : common;
    }

    private void need(List<Term> terms) {
        collectVariables(terms, needed);
    }

    private static void collectVariables(List<Term> terms, Map<String, Token> variables) {
        for (Term term : terms) {
            switch (term) {
                case Term.Variable variable -> variables.putIfAbsent(variable.name().text(), variable.name());
                case Term.Constant constant -> { }
                case Term.Function function -> collectVariables(function.arguments(), variables);
            }
        }
    }

    private List<Diagnostic> unboundVariables() {
        List<Diagnostic> diagnostics = new ArrayList<>();
        needed.forEach((name, place) -> {
            if (!bound.contains(name)) {
                String problem = partiallyBound.contains(name)
                        ? "solo toma su valor en algunas alternativas de un «or»"
                        : "no toma su valor de ninguna condición positiva";
                diagnostics.add(Diagnostic.at(Diagnostic.Level.STATIC, "«" + name + "» " + problem, place));
            }
        });
        return diagnostics;
    }
}
