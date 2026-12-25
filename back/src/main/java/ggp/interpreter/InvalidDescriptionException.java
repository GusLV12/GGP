package ggp.interpreter;

/**
 * Se lanza cuando la descripción no pertenece al lenguaje. El análisis se detiene en el primer error,
 * porque un paréntesis faltante provocaría muchos errores falsos después.
 */
public final class InvalidDescriptionException extends Exception {
    private static final long serialVersionUID = 1L;

    private final Diagnostic diagnostic;

    public InvalidDescriptionException(Diagnostic diagnostic) {
        // Sin traza de llamadas: rechazar un archivo es un resultado normal, no una falla del programa.
        super(diagnostic.toString(), null, false, false);
        this.diagnostic = diagnostic;
    }

    public Diagnostic diagnostic() {
        return diagnostic;
    }
}
