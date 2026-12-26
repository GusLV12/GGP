package ggp.interpreter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Comprueba si una descripción bien escrita también tiene sentido como juego.
 *
 * <p>A diferencia del análisis sintáctico, aquí un error no provoca otros falsos: se reúnen todos para
 * poder corregirlos de una vez. Faltan la estratificación, la recursión y el uso de las relaciones
 * reservadas (RA-06 a RA-08).
 */
final class Validator {
    private Validator() {
    }

    static Program validate(List<Rule> rules) throws InvalidDescriptionException {
        SignatureAnalyzer analyzer = new SignatureAnalyzer();
        analyzer.analyze(rules);
        List<Diagnostic> diagnostics = new ArrayList<>(analyzer.diagnostics());
        diagnostics.addAll(DisjunctionExpander.check(rules));
        diagnostics.addAll(SafetyChecker.check(rules));

        if (!diagnostics.isEmpty()) {
            diagnostics.sort(Comparator.comparingInt(Diagnostic::line).thenComparingInt(Diagnostic::column));
            throw new InvalidDescriptionException(diagnostics);
        }
        return new Program(DisjunctionExpander.expand(rules), analyzer.signature());
    }
}
