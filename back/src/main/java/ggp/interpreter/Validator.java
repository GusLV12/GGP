package ggp.interpreter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Comprueba si una descripción bien escrita también tiene sentido como juego: las cinco condiciones de una
 * descripción GDL válida del capítulo 4.
 *
 * <p>A diferencia del análisis sintáctico, aquí un error no impide seguir revisando: se reúnen todos para
 * poder corregirlos de una vez.
 */
final class Validator {
    private Validator() {
    }

    static Program validate(List<Rule> rules) throws InvalidDescriptionException {
        SignatureAnalyzer analyzer = new SignatureAnalyzer();
        analyzer.analyze(rules);
        DependencyGraph graph = new DependencyGraph(rules);

        List<Diagnostic> diagnostics = new ArrayList<>(analyzer.diagnostics());
        diagnostics.addAll(DisjunctionExpander.check(rules));
        diagnostics.addAll(SafetyChecker.check(rules));
        diagnostics.addAll(DependencyChecker.check(rules, graph));
        diagnostics.addAll(ReservedUsageChecker.check(rules, graph));

        if (!diagnostics.isEmpty()) {
            diagnostics.sort(Comparator.comparingInt(Diagnostic::line).thenComparingInt(Diagnostic::column));
            throw new InvalidDescriptionException(diagnostics);
        }
        return new Program(DisjunctionExpander.expand(rules), analyzer.signature(), graph.strata());
    }
}
