package ggp.game;

import ggp.interpreter.Term;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Situación de la partida: los fluents que se cumplen en ese momento, como {@code (cell 1 1 x)}. Lo que no
 * aparece es falso.
 *
 * <p>Dos estados con los mismos fluents son iguales, aunque se haya llegado a ellos por caminos distintos.
 */
public final class State {
    private final Set<Term> fluents;

    /** Se calcula una vez: la búsqueda guarda los estados en tablas y lo consulta muchas veces. */
    private final int hash;

    public State(Collection<Term> fluents) {
        // Conserva el orden recibido, para que dos ejecuciones iguales muestren lo mismo.
        this.fluents = Collections.unmodifiableSet(new LinkedHashSet<>(fluents));
        this.hash = spreadHash(this.fluents);
    }

    /**
     * Un conjunto suma los códigos de sus elementos, y así dos tableros con las mismas fichas en distinto lugar
     * suelen dar la misma suma. Revolver los bits de cada código antes de sumarlo evita esos choques.
     */
    private static int spreadHash(Set<Term> fluents) {
        int sum = 0;
        for (Term fluent : fluents) {
            int mixed = fluent.hashCode();
            mixed = (mixed ^ (mixed >>> 16)) * 0x85ebca6b;
            mixed = (mixed ^ (mixed >>> 13)) * 0xc2b2ae35;
            sum += mixed ^ (mixed >>> 16);
        }
        return sum;
    }

    /** Fluents que se cumplen; el conjunto no se puede modificar. */
    public Set<Term> fluents() {
        return fluents;
    }

    public boolean contains(Term fluent) {
        return fluents.contains(fluent);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof State state && hash == state.hash && fluents.equals(state.fluents);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return fluents.toString();
    }
}
