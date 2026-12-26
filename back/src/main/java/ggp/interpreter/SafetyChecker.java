package ggp.interpreter;

import java.util.ArrayList;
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
 */
final class SafetyChecker {
    private SafetyChecker() {
    }

    static List<Diagnostic> check(List<Rule> rules) {
        List<Diagnostic> diagnostics = new ArrayList<>();
        for (Rule rule : rules) {
            Map<String, Token> unbound = findVariablesThatNeedValue(rule);
            unbound.keySet().removeAll(RuleInspector.boundVariables(rule.body(), atom -> true));
            if (!unbound.isEmpty()) {
                Set<String> sometimesBound = findPositiveVariables(rule);
                unbound.forEach((name, place) ->
                        diagnostics.add(unboundVariable(place, sometimesBound.contains(name))));
            }
        }
        return diagnostics;
    }

    /** Variables de la conclusión, de las negaciones y de los {@code distinct}, con su primer lugar. */
    private static Map<String, Token> findVariablesThatNeedValue(Rule rule) {
        Map<String, Token> needed = new LinkedHashMap<>();
        RuleInspector.collectVariables(rule.head().arguments(), needed);
        rule.body().forEach(literal -> collectNeeded(literal, needed));
        return needed;
    }

    private static void collectNeeded(Literal literal, Map<String, Token> needed) {
        switch (literal) {
            case Literal.Positive positive -> { }
            case Literal.Negative negative -> RuleInspector.collectVariables(negative.atom().arguments(), needed);
            case Literal.Distinct distinct ->
                    RuleInspector.collectVariables(List.of(distinct.left(), distinct.right()), needed);
            case Literal.Disjunction disjunction ->
                    disjunction.alternatives().forEach(alternative -> collectNeeded(alternative, needed));
        }
    }

    /** Variables que están en alguna condición positiva, aunque sea en una sola alternativa de un {@code or}. */
    private static Set<String> findPositiveVariables(Rule rule) {
        Map<String, Token> positive = new LinkedHashMap<>();
        RuleInspector.visitAtoms(rule.body(), (atom, negated) -> {
            if (!negated) {
                RuleInspector.collectVariables(atom.arguments(), positive);
            }
        });
        return positive.keySet();
    }

    private static Diagnostic unboundVariable(Token variable, boolean sometimesBound) {
        String problem = sometimesBound
                ? "solo toma su valor en algunas alternativas de un «or»"
                : "no toma su valor de ninguna condición positiva";
        return Diagnostic.at(Diagnostic.Level.STATIC, "«" + variable.text() + "» " + problem, variable);
    }
}
