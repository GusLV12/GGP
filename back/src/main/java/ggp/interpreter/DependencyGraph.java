package ggp.interpreter;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Grafo de dependencias del capítulo 4: qué relaciones hay que conocer para calcular otras.
 *
 * <p>Los vértices son las relaciones. La flecha {@code q → p} indica que alguna regla con conclusión
 * {@code p} consulta {@code q}, y es negativa si la consulta con {@code not}. Los recorridos usan pilas
 * propias en lugar de llamadas recursivas, para admitir cadenas largas de relaciones.
 *
 * <p>Las consultas que usan mal una palabra reservada, como una regla que concluye {@code true}, no se
 * agregan: {@link ReservedUsageChecker} ya las señala, y contarlas haría parecer incorrectas otras reglas.
 */
final class DependencyGraph {
    /** Flecha hacia una relación; el origen es la relación que la guarda. */
    private record Edge(String target, boolean negative) { }

    /** Flechas que salen de cada relación, sin repetir. */
    private final Map<String, Set<Edge>> outgoing = new LinkedHashMap<>();
    /**
     * Componente fuertemente conexo de cada relación: dos relaciones comparten número si cada una depende de
     * la otra. Los números siguen el orden de cálculo: las flechas entre componentes van del menor al mayor.
     */
    private final Map<String, Integer> components = new HashMap<>();
    /** Relaciones en el orden de su componente. */
    private final List<String> evaluationOrder = new ArrayList<>();

    DependencyGraph(List<Rule> rules) {
        for (Rule rule : rules) {
            String head = rule.head().name().text();
            outgoing.computeIfAbsent(head, name -> new HashSet<>());
            RuleInspector.visitAtoms(rule.body(), (atom, negated) -> {
                String source = atom.name().text();
                Set<Edge> edges = outgoing.computeIfAbsent(source, name -> new HashSet<>());
                if (!isMisplaced(source, head)) {
                    edges.add(new Edge(head, negated));
                }
            });
        }
        findComponents();
    }

    /** Indica si la flecha {@code source → target}, que está en alguna regla, forma parte de un ciclo. */
    boolean isInCycle(String source, String target) {
        return inSameComponent(source, target) && !isMisplaced(source, target);
    }

    private boolean inSameComponent(String first, String second) {
        return components.get(first).equals(components.get(second));
    }

    private static boolean isMisplaced(String source, String target) {
        return ReservedUsageChecker.ONLY_IN_HEADS.contains(source)
                || ReservedUsageChecker.ONLY_IN_BODIES.contains(target);
    }

    /** Relaciones que dependen de {@code source} por un camino que no pasa por {@code excluded}. */
    Set<String> dependentsOf(String source, String excluded) {
        Set<String> reached = new HashSet<>();
        Deque<String> pending = new ArrayDeque<>(List.of(source));
        while (!pending.isEmpty()) {
            for (Edge edge : outgoing.getOrDefault(pending.pop(), Set.of())) {
                if (!edge.target().equals(excluded) && reached.add(edge.target())) {
                    pending.push(edge.target());
                }
            }
        }
        return reached;
    }

    /**
     * Estrato mínimo de cada relación: el nivel en el que puede calcularse. Una relación va en el mismo nivel
     * que las que consulta, o en uno superior si las consulta negadas. Solo tiene sentido si ningún ciclo
     * contiene una negación.
     */
    Map<String, Integer> strata() {
        Map<String, Integer> strata = new HashMap<>();
        // Las relaciones de un ciclo comparten nivel, así que se calcula uno por componente.
        Map<Integer, Integer> levels = new HashMap<>();
        for (String source : evaluationOrder) {
            int level = levels.computeIfAbsent(components.get(source), component -> 0);
            strata.put(source, level);
            for (Edge edge : outgoing.get(source)) {
                if (!inSameComponent(source, edge.target())) {
                    levels.merge(components.get(edge.target()), edge.negative() ? level + 1 : level, Math::max);
                }
            }
        }
        return strata;
    }

    // ---- componentes fuertemente conexos: algoritmo de Kosaraju, en tiempo lineal

    /**
     * Primero ordena las relaciones según cuándo termina su recorrido hacia adelante. Después recorre las
     * flechas al revés en el orden contrario: lo que alcanza cada recorrido es un componente.
     */
    private void findComponents() {
        List<String> finished = sortByFinishTime();
        Map<String, List<String>> incoming = new HashMap<>();
        outgoing.forEach((source, edges) -> edges.forEach(edge ->
                incoming.computeIfAbsent(edge.target(), name -> new ArrayList<>()).add(source)));

        int component = 0;
        for (String root : finished.reversed()) {
            if (components.containsKey(root)) {
                continue;
            }
            Deque<String> pending = new ArrayDeque<>(List.of(root));
            components.put(root, component);
            while (!pending.isEmpty()) {
                String current = pending.pop();
                evaluationOrder.add(current);
                for (String source : incoming.getOrDefault(current, List.of())) {
                    if (components.putIfAbsent(source, component) == null) {
                        pending.push(source);
                    }
                }
            }
            component++;
        }
    }

    private List<String> sortByFinishTime() {
        List<String> finished = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        // Una relación entra dos veces en la pila: al llegar a ella y, ya visitada, para anotar que terminó.
        Deque<Visit> pending = new ArrayDeque<>();
        for (String root : outgoing.keySet()) {
            pending.push(new Visit(root, false));
            while (!pending.isEmpty()) {
                Visit visit = pending.pop();
                if (visit.finishing()) {
                    finished.add(visit.relation());
                } else if (visited.add(visit.relation())) {
                    pending.push(new Visit(visit.relation(), true));
                    outgoing.get(visit.relation()).forEach(edge -> pending.push(new Visit(edge.target(), false)));
                }
            }
        }
        return finished;
    }

    private record Visit(String relation, boolean finishing) { }
}
