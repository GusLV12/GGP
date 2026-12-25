package ggp.interpreter;

import java.util.List;

/**
 * Afirmación que puede ser verdadera o falsa: una relación y sus argumentos, como {@code (role x)}.
 * Sin argumentos se escribe solo el nombre, como {@code terminal}.
 */
public record Atom(Token name, List<Term> arguments) {
    public Atom {
        arguments = List.copyOf(arguments);
    }

    @Override
    public String toString() {
        return arguments.isEmpty() ? name.text() : GdlFormat.list(name.text(), arguments);
    }
}
