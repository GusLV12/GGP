package ggp.inference;

import ggp.interpreter.Atom;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Modelo estándar: el conjunto de hechos verdaderos. Lo que no está aquí es falso.
 *
 * <p>Los hechos se agrupan por relación, porque cada condición de una regla consulta una sola. Conservan el
 * orden en que se dedujeron, para que dos ejecuciones iguales den la misma respuesta.
 *
 * <p>Un modelo puede apoyarse en otro ya terminado: agrega relaciones nuevas sin copiar las anteriores.
 */
public final class Model {
    private final Map<String, Set<Atom>> facts = new HashMap<>();
    private final Model base;
    private int size;

    /** Modelo vacío que no se apoya en otro. */
    Model() {
        base = null;
    }

    /** Modelo que empieza con todo lo que tiene {@code base}; las relaciones que agregue deben ser otras. */
    Model(Model base) {
        this.base = base;
        size = base.size;
    }

    public boolean contains(Atom fact) {
        return factsOf(fact.name().text()).contains(fact);
    }

    /** Hechos de una relación, o un conjunto vacío si no se dedujo ninguno. No se puede modificar. */
    public Set<Atom> factsOf(String relation) {
        Set<Atom> own = facts.get(relation);
        if (own != null) {
            return Collections.unmodifiableSet(own);
        }
        return base == null ? Set.of() : base.factsOf(relation);
    }

    /** Agrega un hecho e indica si era nuevo. */
    boolean add(Atom fact) {
        boolean added = facts.computeIfAbsent(fact.name().text(), name -> new LinkedHashSet<>()).add(fact);
        if (added) {
            size++;
        }
        return added;
    }

    int size() {
        return size;
    }
}
