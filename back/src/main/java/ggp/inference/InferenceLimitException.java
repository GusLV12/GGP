package ggp.inference;

/** Se lanza cuando una descripción válida pide más de lo que el programa puede calcular sin agotar la memoria. */
public final class InferenceLimitException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    InferenceLimitException(String message) {
        super(message);
    }
}
