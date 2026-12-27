package ggp.game;

/** Se lanza cuando un jugador intenta una acción que las reglas no permiten en ese estado. */
public final class IllegalActionException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    IllegalActionException(String message) {
        super(message);
    }
}
