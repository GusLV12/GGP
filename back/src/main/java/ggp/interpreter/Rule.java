package ggp.interpreter;

import java.util.ArrayList;
import java.util.List;

/**
 * Sentencia de una descripción: la cabeza se cumple si se cumplen todos los literales del cuerpo.
 *
 * <p>Con el cuerpo vacío no hay condiciones; {@code (role x)} y {@code (<= (role x))} dan la misma regla.
 */
public record Rule(Atom head, List<Literal> body) {
    public Rule {
        body = List.copyOf(body);
    }

    @Override
    public String toString() {
        if (body.isEmpty()) {
            return head.toString();
        }
        List<Object> parts = new ArrayList<>();
        parts.add(head);
        parts.addAll(body);
        return GdlFormat.list("<=", parts);
    }
}
