package ggp.inference;

import ggp.interpreter.Atom;
import ggp.interpreter.Term;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Valores que toman las variables mientras se prueba una regla; es la sustitución θ del reporte.
 *
 * <p>Recuerda en qué orden recibieron valor, para poder deshacer los últimos y probar con otro hecho sin
 * copiar los demás.
 */
final class Bindings {
    private final Map<String, Term> values = new HashMap<>();
    private final Deque<String> assigned = new ArrayDeque<>();

    /** Marca a la que después se puede volver con {@link #undoTo}. */
    int mark() {
        return assigned.size();
    }

    /** Quita el valor de las variables que lo recibieron después de la marca. */
    void undoTo(int mark) {
        while (assigned.size() > mark) {
            values.remove(assigned.pop());
        }
    }

    /**
     * Busca valores que hagan iguales un átomo de la regla y un hecho de la misma relación. Si no los hay,
     * puede dejar algunas variables con valor: quien llama debe volver a su marca.
     */
    boolean match(Atom pattern, Atom fact) {
        return matchAll(pattern.arguments(), fact.arguments());
    }

    private boolean matchAll(List<Term> patterns, List<Term> values) {
        if (patterns.size() != values.size()) {
            return false; // solo ocurre si un hecho de entrada no sigue la forma que usa la descripción
        }
        for (int i = 0; i < patterns.size(); i++) {
            if (!match(patterns.get(i), values.get(i))) {
                return false;
            }
        }
        return true;
    }

    private boolean match(Term pattern, Term value) {
        return switch (pattern) {
            case Term.Variable variable -> bind(variable.name().text(), value);
            case Term.Constant constant -> constant.equals(value);
            case Term.Function function -> value instanceof Term.Function other
                    && function.name().equals(other.name())
                    && matchAll(function.arguments(), other.arguments());
        };
    }

    /** Da valor a la variable o, si ya tenía uno, comprueba que sea el mismo. */
    private boolean bind(String variable, Term value) {
        Term previous = values.putIfAbsent(variable, value);
        if (previous == null) {
            assigned.push(variable);
            return true;
        }
        return previous.equals(value);
    }

    /** Indica si todas las variables de estos términos ya tienen valor. */
    boolean coverAll(List<Term> terms) {
        for (Term term : terms) {
            boolean covered = switch (term) {
                case Term.Variable variable -> values.containsKey(variable.name().text());
                case Term.Constant constant -> true;
                case Term.Function function -> coverAll(function.arguments());
            };
            if (!covered) {
                return false;
            }
        }
        return true;
    }

    /** Escribe el átomo con los valores actuales; todas sus variables deben tener uno. */
    Atom apply(Atom atom) {
        return atom.arguments().isEmpty() ? atom : new Atom(atom.name(), applyAll(atom.arguments()));
    }

    Term apply(Term term) {
        return switch (term) {
            case Term.Variable variable -> values.get(variable.name().text());
            case Term.Constant constant -> constant;
            case Term.Function function -> new Term.Function(function.name(), applyAll(function.arguments()));
        };
    }

    private List<Term> applyAll(List<Term> terms) {
        List<Term> applied = new ArrayList<>(terms.size());
        for (Term term : terms) {
            applied.add(apply(term));
        }
        return applied;
    }
}
