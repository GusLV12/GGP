package ggp.interpreter;

import java.util.ArrayList;
import java.util.List;

/**
 * Elimina los {@code or}: reemplaza cada regla por una regla por alternativa, sin cambiar su significado.
 *
 * <p>Por ejemplo, {@code (<= p (or a b) c)} se convierte en {@code (<= p a c)} y {@code (<= p b c)}. Con
 * varios {@code or} en la misma regla se combinan todas sus alternativas. Como las combinaciones se
 * multiplican, primero se calcula el tamaño del resultado con {@link #check} y solo después se construye.
 */
final class DisjunctionExpander {
    /** Tope de reglas que pueden salir de una sola. */
    static final int MAX_COMBINATIONS = 1_000;
    /** Tope de condiciones que pueden escribirse en toda la descripción al separar los {@code or}. */
    static final int MAX_EXPANDED_LITERALS = 1_000_000;

    private DisjunctionExpander() {
    }

    /** Señala las reglas que pasan de su tope y la primera con la que se rebasa el total. */
    static List<Diagnostic> check(List<Rule> rules) {
        List<Diagnostic> diagnostics = new ArrayList<>();
        long expandedLiterals = 0;
        for (Rule rule : rules) {
            if (!hasDisjunction(rule)) {
                continue;
            }
            long combinations = countCombinations(rule);
            if (combinations > MAX_COMBINATIONS) {
                diagnostics.add(errorAt(rule,
                        "Los «or» de esta regla dan más de " + MAX_COMBINATIONS + " combinaciones"));
                continue;
            }
            boolean alreadyExceeded = expandedLiterals > MAX_EXPANDED_LITERALS;
            expandedLiterals += combinations * rule.body().size();
            if (!alreadyExceeded && expandedLiterals > MAX_EXPANDED_LITERALS) {
                diagnostics.add(errorAt(rule, "Al separar los «or», la descripción pasa de "
                        + MAX_EXPANDED_LITERALS + " condiciones"));
            }
        }
        return diagnostics;
    }

    /** Separa los {@code or} de unas reglas que ya pasaron {@link #check}. */
    static List<Rule> expand(List<Rule> rules) {
        List<Rule> expanded = new ArrayList<>();
        for (Rule rule : rules) {
            if (hasDisjunction(rule)) {
                expanded.addAll(expand(rule));
            } else {
                expanded.add(rule);
            }
        }
        return expanded;
    }

    private static List<Rule> expand(Rule rule) {
        List<List<Literal>> options = rule.body().stream().map(DisjunctionExpander::flatten).toList();
        int combinations = (int) countCombinations(rule);
        List<Rule> expanded = new ArrayList<>(combinations);
        for (int index = 0; index < combinations; index++) {
            expanded.add(new Rule(rule.head(), selectCombination(options, index, combinations)));
        }
        return expanded;
    }

    /**
     * Elige una alternativa por condición. El índice se lee como un número en el que cada condición es una
     * cifra, con tantos valores como alternativas; así cada índice da una combinación diferente.
     */
    private static List<Literal> selectCombination(List<List<Literal>> options, int index, int combinations) {
        List<Literal> body = new ArrayList<>(options.size());
        int remaining = index;
        int weight = combinations;
        for (List<Literal> alternatives : options) {
            weight /= alternatives.size();
            body.add(alternatives.get(remaining / weight));
            remaining %= weight;
        }
        return body;
    }

    private static boolean hasDisjunction(Rule rule) {
        return rule.body().stream().anyMatch(literal -> literal instanceof Literal.Disjunction);
    }

    /** Número de reglas que resultan; deja de multiplicar en cuanto rebasa el tope. */
    private static long countCombinations(Rule rule) {
        long combinations = 1;
        for (Literal literal : rule.body()) {
            combinations *= flatten(literal).size();
            if (combinations > MAX_COMBINATIONS) {
                break;
            }
        }
        return combinations;
    }

    /** Alternativas de un literal. Un {@code or} dentro de otro aporta las suyas a la misma lista. */
    private static List<Literal> flatten(Literal literal) {
        if (literal instanceof Literal.Disjunction disjunction) {
            return disjunction.alternatives().stream().flatMap(option -> flatten(option).stream()).toList();
        }
        return List.of(literal);
    }

    private static Diagnostic errorAt(Rule rule, String message) {
        return Diagnostic.at(Diagnostic.Level.STATIC, message, rule.head().name());
    }
}
