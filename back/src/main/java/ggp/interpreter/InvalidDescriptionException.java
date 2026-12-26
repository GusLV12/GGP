package ggp.interpreter;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Se lanza cuando la descripción no pertenece al lenguaje. El léxico y la gramática se detienen en el
 * primer error, porque un paréntesis faltante provocaría muchos falsos después; la validación los reúne.
 */
public final class InvalidDescriptionException extends Exception {
    private static final long serialVersionUID = 1L;

    private final Diagnostic[] diagnostics;

    public InvalidDescriptionException(Diagnostic diagnostic) {
        this(List.of(diagnostic));
    }

    /** Recibe al menos un diagnóstico; el mensaje lleva uno por línea. */
    public InvalidDescriptionException(List<Diagnostic> diagnostics) {
        // Sin traza de llamadas: rechazar un archivo es un resultado normal, no una falla del programa.
        super(diagnostics.stream().map(Diagnostic::toString).collect(Collectors.joining("\n")), null, false, false);
        this.diagnostics = diagnostics.toArray(Diagnostic[]::new);
    }

    /** El primer diagnóstico, que es el único en el léxico y la gramática. */
    public Diagnostic diagnostic() {
        return diagnostics[0];
    }

    public List<Diagnostic> diagnostics() {
        return List.of(diagnostics);
    }
}
