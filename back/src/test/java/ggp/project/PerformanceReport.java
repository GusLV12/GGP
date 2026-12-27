package ggp.project;

import ggp.game.Game;
import ggp.game.Position;
import ggp.game.State;
import ggp.interpreter.Program;
import ggp.interpreter.Term;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Mide cuánto tarda el intérprete en cada juego. No es una prueba: los tiempos dependen del equipo. Se ejecuta
 * después de compilar con {@code java -cp "target/classes;target/test-classes" ggp.project.PerformanceReport}.
 */
public final class PerformanceReport {
    private static final long MEASURED_NANOS = 2_000_000_000L;
    private static final int LOADS = 200;

    private PerformanceReport() {
    }

    public static void main(String[] args) throws Exception {
        System.out.printf("%-8s %12s %12s %14s %14s%n", "Juego", "Cargar (ms)", "Estado (us)", "Sucesor (us)",
                "Partidas/s");
        measure("Resta", Descriptions.subtraction());
        measure("Gato", Descriptions.ticTacToe());
        measure("Rastro", Descriptions.rastro());
    }

    private static void measure(String name, String text) throws Exception {
        Program program = Validation.validate(text);
        for (int i = 0; i < LOADS; i++) { // Java acelera el código después de ejecutarlo varias veces
            Game.load(program);
        }
        long start = System.nanoTime();
        for (int i = 0; i < LOADS; i++) {
            Game.load(program);
        }
        double loadMillis = (System.nanoTime() - start) / 1e6 / LOADS;

        Game game = Game.load(program);
        playFor(game, MEASURED_NANOS / 2);
        Times times = playFor(game, MEASURED_NANOS);
        System.out.printf("%-8s %12.2f %12.1f %14.1f %14.0f%n", name, loadMillis,
                times.positionNanos / 1e3 / times.positions, times.successorNanos / 1e3 / times.successors,
                times.matches * 1e9 / (times.positionNanos + times.successorNanos));
    }

    /** Juega partidas al azar durante el tiempo dado. */
    private static Times playFor(Game game, long nanos) {
        Random random = new Random(1);
        Times times = new Times();
        while (times.positionNanos + times.successorNanos < nanos) {
            State state = game.initialState();
            while (true) {
                long before = System.nanoTime();
                Position position = game.position(state);
                times.positionNanos += System.nanoTime() - before;
                times.positions++;
                if (position.isTerminal()) {
                    break;
                }
                List<Term> actions = new ArrayList<>();
                for (Term role : game.roles()) {
                    List<Term> legal = position.legalActions(role);
                    actions.add(legal.get(random.nextInt(legal.size())));
                }
                before = System.nanoTime();
                state = position.successor(actions);
                times.successorNanos += System.nanoTime() - before;
                times.successors++;
            }
            times.matches++;
        }
        return times;
    }

    private static final class Times {
        private long positionNanos;
        private long successorNanos;
        private long positions;
        private long successors;
        private long matches;
    }
}
