package ggp.interpreter;

import java.util.List;

/** Condición en el cuerpo de una regla. */
public sealed interface Literal {

    /** El átomo debe cumplirse. */
    record Positive(Atom atom) implements Literal {
        @Override
        public String toString() {
            return atom.toString();
        }
    }

    /** El átomo no debe cumplirse: {@code (not átomo)}. */
    record Negative(Atom atom) implements Literal {
        @Override
        public String toString() {
            return GdlFormat.list("not", List.of(atom));
        }
    }

    /** Los dos términos deben ser diferentes: {@code (distinct a b)}. */
    record Distinct(Term left, Term right) implements Literal {
        @Override
        public String toString() {
            return GdlFormat.list("distinct", List.of(left, right));
        }
    }

    /** Debe cumplirse al menos una de las alternativas: {@code (or a b)}. */
    record Disjunction(List<Literal> alternatives) implements Literal {
        public Disjunction {
            alternatives = List.copyOf(alternatives);
        }

        @Override
        public String toString() {
            return GdlFormat.list("or", alternatives);
        }
    }
}
