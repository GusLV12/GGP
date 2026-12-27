package ggp.game;

/** Se lanza cuando las reglas son válidas, pero durante la partida no describen un juego bien formado. */
public final class IllFormedGameException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    IllFormedGameException(String message) {
        super(message);
    }
}
