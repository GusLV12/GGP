package ggp.interpreter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Comprueba que las relaciones reservadas se usen según su significado (RA-08, tabla de restricciones de uso
 * del capítulo 4). Por ejemplo, si {@code legal} dependiera de {@code does}, las jugadas permitidas cambiarían
 * según la jugada que se elija.
 */
final class ReservedUsageChecker {
    /** Resultados que el motor calcula: las reglas los concluyen, pero no los consultan. */
    static final Set<String> ONLY_IN_HEADS = Set.of("init", "next");
    /** Datos que el motor entrega, el estado y las jugadas: las reglas los consultan, pero no los concluyen. */
    static final Set<String> ONLY_IN_BODIES = Set.of("true", "does");
    /**
     * Relaciones de las que cada una no puede depender, ni directamente ni a través de otras. La tabla del
     * reporte también prohíbe que {@code init} dependa de {@code next}; no está aquí porque ninguna regla puede
     * consultar {@code next}.
     */
    private static final Map<String, List<String>> FORBIDDEN_DEPENDENCIES = Map.of(
            "init", List.of("true", "does", "legal", "terminal", "goal"),
            "legal", List.of("does"),
            "terminal", List.of("does"),
            "goal", List.of("does"),
            "base", List.of("true", "does"),
            "input", List.of("true", "does"));

    private final List<Rule> rules;
    private final DependencyGraph graph;
    private final List<Diagnostic> diagnostics = new ArrayList<>();

    private ReservedUsageChecker(List<Rule> rules, DependencyGraph graph) {
        this.rules = rules;
        this.graph = graph;
    }

    static List<Diagnostic> check(List<Rule> rules, DependencyGraph graph) {
        ReservedUsageChecker checker = new ReservedUsageChecker(rules, graph);
        rules.forEach(checker::checkPositions);
        FORBIDDEN_DEPENDENCIES.forEach(checker::checkDependencies);
        return checker.diagnostics;
    }

    private void checkPositions(Rule rule) {
        Token head = rule.head().name();
        if (ONLY_IN_BODIES.contains(head.text())) {
            report("«" + head.text() + "» no puede ser la conclusión de una regla ni un hecho", head);
        }
        if (head.text().equals("role") && !rule.body().isEmpty()) {
            report("«role» solo puede declararse con hechos, sin condiciones", head);
        }
        RuleInspector.visitAtoms(rule.body(), (atom, negated) -> {
            if (ONLY_IN_HEADS.contains(atom.name().text())) {
                report("«" + atom.name().text() + "» solo puede usarse como conclusión de una regla", atom.name());
            }
        });
    }

    /** Señala, en las reglas que concluyen {@code relation}, cada condición que trae una dependencia prohibida. */
    private void checkDependencies(String relation, List<String> forbidden) {
        // Los caminos que vuelven a pasar por la relación se descartan: su origen se señala en otra condición.
        Map<String, Set<String>> dependents = new LinkedHashMap<>();
        forbidden.forEach(source -> dependents.put(source, graph.dependentsOf(source, relation)));
        for (Rule rule : rules) {
            if (rule.head().name().text().equals(relation)) {
                RuleInspector.visitAtoms(rule.body(),
                        (atom, negated) -> checkCondition(relation, atom.name(), dependents));
            }
        }
    }

    private void checkCondition(String relation, Token condition, Map<String, Set<String>> dependents) {
        if (ONLY_IN_HEADS.contains(condition.text())) {
            return; // ya se señaló que no puede consultarse
        }
        String prohibition = "«" + relation + "» no puede depender de ";
        if (dependents.containsKey(condition.text())) {
            report(prohibition + "«" + condition.text() + "»", condition);
            return;
        }
        List<String> sources = dependents.entrySet().stream()
                .filter(entry -> entry.getValue().contains(condition.text()))
                .map(entry -> "«" + entry.getKey() + "»")
                .toList();
        if (!sources.isEmpty()) {
            report(prohibition + String.join(" ni ", sources) + ", y depende a través de «" + condition.text() + "»",
                    condition);
        }
    }

    private void report(String message, Token place) {
        diagnostics.add(Diagnostic.at(Diagnostic.Level.STATIC, message, place));
    }
}
