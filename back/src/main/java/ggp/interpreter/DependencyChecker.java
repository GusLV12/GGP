package ggp.interpreter;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Comprueba los ciclos de la descripción: que ninguno pase por una negación (RA-06) y que ninguno pueda crear
 * términos cada vez más largos (RA-07).
 */
final class DependencyChecker {
    private final DependencyGraph graph;
    private final List<Diagnostic> diagnostics = new ArrayList<>();

    private DependencyChecker(DependencyGraph graph) {
        this.graph = graph;
    }

    static List<Diagnostic> check(List<Rule> rules, DependencyGraph graph) {
        DependencyChecker checker = new DependencyChecker(graph);
        rules.forEach(checker::checkRule);
        return checker.diagnostics;
    }

    /** Solo importan las consultas que cierran un ciclo: las de relaciones que también dependen de la conclusión. */
    private void checkRule(Rule rule) {
        String head = rule.head().name().text();
        List<Atom> recursive = new ArrayList<>();
        RuleInspector.visitAtoms(rule.body(), (atom, negated) -> {
            if (isInCycle(atom, head)) {
                if (negated) {
                    reportNegationInCycle(head, atom.name());
                } else {
                    recursive.add(atom);
                }
            }
        });
        if (!recursive.isEmpty()) {
            checkRecursiveArguments(rule, recursive);
        }
    }

    private boolean isInCycle(Atom atom, String head) {
        return graph.isInCycle(atom.name().text(), head);
    }

    private void reportNegationInCycle(String head, Token negated) {
        String conclusion = "«" + head + "»";
        String condition = "«" + negated.text() + "»";
        report(negated.text().equals(head)
                ? conclusion + " depende de su propia negación"
                : conclusion + " depende de que no se cumpla " + condition + ", y " + condition + " depende de "
                        + conclusion, negated);
    }

    /**
     * Cada argumento de una consulta recursiva debe ser fijo, repetirse como argumento de la conclusión o ser
     * una variable que toma su valor de una relación fuera del ciclo. Así ningún término crece de una vuelta a
     * la siguiente.
     */
    private void checkRecursiveArguments(Rule rule, List<Atom> recursive) {
        String head = rule.head().name().text();
        Set<Term> repeatable = new HashSet<>(rule.head().arguments());
        Set<String> boundOutside = RuleInspector.boundVariables(rule.body(), atom -> !isInCycle(atom, head));
        for (Atom atom : recursive) {
            for (Term argument : atom.arguments()) {
                boolean bounded = isGround(argument) || repeatable.contains(argument)
                        || argument instanceof Term.Variable && boundOutside.contains(argument.name().text());
                if (!bounded) {
                    report("En la recursión de «" + head + "», «" + argument + "» debe repetirse como argumento "
                            + "de la conclusión o tomar su valor de una relación fuera del ciclo", argument.name());
                }
            }
        }
    }

    /** Un término es fijo si no contiene variables. */
    private static boolean isGround(Term term) {
        return switch (term) {
            case Term.Variable variable -> false;
            case Term.Constant constant -> true;
            case Term.Function function -> function.arguments().stream().allMatch(DependencyChecker::isGround);
        };
    }

    private void report(String message, Token place) {
        diagnostics.add(Diagnostic.at(Diagnostic.Level.STATIC, message, place));
    }
}
