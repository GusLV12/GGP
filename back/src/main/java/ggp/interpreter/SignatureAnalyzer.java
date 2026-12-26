package ggp.interpreter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Obtiene la signatura de las reglas y comprueba que cada nombre se use siempre de la misma manera (RA-03)
 * y que ninguno pertenezca a otro dialecto de GDL (RA-04).
 *
 * <p>Recorre las reglas en el orden del archivo. El primer uso de un nombre fija su papel y su número de
 * argumentos; los demás se comparan con ese. Las palabras reservadas se comparan con su definición.
 */
final class SignatureAnalyzer {
    /** Relaciones con significado fijo en GDL y su número de argumentos. */
    private static final Map<String, Integer> RESERVED_RELATIONS = Map.of(
            "role", 1, "init", 1, "true", 1, "does", 2, "legal", 2,
            "next", 1, "terminal", 0, "goal", 2, "base", 1, "input", 2);

    /** Palabras de GDL-II y GDL-III: información imperfecta, azar y conocimiento de los jugadores. */
    private static final Set<String> OTHER_DIALECTS = Set.of("sees", "random", "knows");

    /** Papel de un nombre; el texto es el que se muestra en los errores. */
    private enum Kind {
        CONSTANT("constante"), FUNCTION("función"), RELATION("relación");

        private final String label;

        Kind(String label) {
            this.label = label;
        }
    }

    /** Forma en que aparece un nombre. Dos usos son iguales aunque estén en lugares distintos. */
    private record Usage(Token name, Kind kind, int arity) { }

    private final Map<String, Usage> firstUsages = new HashMap<>();
    /** Usos ya revisados; evita repetir el mismo error cada vez que aparece. */
    private final Set<Usage> checkedUsages = new HashSet<>();
    private final List<Diagnostic> diagnostics = new ArrayList<>();

    void analyze(List<Rule> rules) {
        for (Rule rule : rules) {
            visitAtom(rule.head());
            rule.body().forEach(this::visitLiteral);
        }
    }

    List<Diagnostic> diagnostics() {
        return List.copyOf(diagnostics);
    }

    Signature signature() {
        Set<String> constants = new HashSet<>();
        Map<String, Integer> functions = new HashMap<>();
        Map<String, Integer> relations = new HashMap<>();
        firstUsages.forEach((name, usage) -> {
            switch (usage.kind()) {
                case CONSTANT -> constants.add(name);
                case FUNCTION -> functions.put(name, usage.arity());
                case RELATION -> relations.put(name, usage.arity());
            }
        });
        return new Signature(constants, functions, relations);
    }

    // ---- recorrido: el lugar de un nombre en la regla determina su papel

    private void visitLiteral(Literal literal) {
        switch (literal) {
            case Literal.Positive positive -> visitAtom(positive.atom());
            case Literal.Negative negative -> visitAtom(negative.atom());
            case Literal.Distinct distinct -> {
                visitTerm(distinct.left());
                visitTerm(distinct.right());
            }
            case Literal.Disjunction disjunction -> disjunction.alternatives().forEach(this::visitLiteral);
        }
    }

    private void visitAtom(Atom atom) {
        check(new Usage(atom.name(), Kind.RELATION, atom.arguments().size()));
        atom.arguments().forEach(this::visitTerm);
    }

    private void visitTerm(Term term) {
        switch (term) {
            case Term.Variable variable -> { } // las variables no forman parte de la signatura
            case Term.Constant constant -> check(new Usage(constant.name(), Kind.CONSTANT, 0));
            case Term.Function function -> {
                check(new Usage(function.name(), Kind.FUNCTION, function.arguments().size()));
                function.arguments().forEach(this::visitTerm);
            }
        }
    }

    // ---- comprobaciones

    private void check(Usage usage) {
        if (!checkedUsages.add(usage)) {
            return;
        }
        String name = usage.name().text();
        if (OTHER_DIALECTS.contains(name)) {
            report(usage, "pertenece a otro dialecto de GDL y no se admite");
            return;
        }
        Usage first = firstUsages.putIfAbsent(name, usage);
        if (RESERVED_RELATIONS.containsKey(name)) {
            checkReserved(usage, RESERVED_RELATIONS.get(name));
        } else if (first != null) {
            checkConsistency(usage, first);
        }
    }

    private void checkReserved(Usage usage, int expectedArity) {
        if (usage.kind() != Kind.RELATION) {
            report(usage, "es una palabra reservada y no puede usarse como " + usage.kind().label);
        } else if (usage.arity() != expectedArity) {
            String expected = expectedArity == 0 ? "no lleva argumentos" : "lleva " + countArguments(expectedArity);
            String actual = usage.arity() == 0 ? "no tiene argumentos" : "tiene " + countArguments(usage.arity());
            report(usage, expected + " y aquí " + actual);
        }
    }

    private void checkConsistency(Usage usage, Usage first) {
        String firstLine = " y en la línea " + first.name().line() + " ";
        if (usage.kind() != first.kind()) {
            report(usage, "se usa aquí como " + usage.kind().label + firstLine + "como " + first.kind().label);
        } else if (usage.arity() != first.arity()) {
            report(usage, "se usa aquí " + describeArity(usage.arity()) + firstLine + describeArity(first.arity()));
        }
    }

    private static String describeArity(int arity) {
        return arity == 0 ? "sin argumentos" : "con " + countArguments(arity);
    }

    private static String countArguments(int arity) {
        return arity == 1 ? "1 argumento" : arity + " argumentos";
    }

    private void report(Usage usage, String problem) {
        String message = "«" + usage.name().text() + "» " + problem;
        diagnostics.add(Diagnostic.at(Diagnostic.Level.STATIC, message, usage.name()));
    }
}
