package ggp.project;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Descripciones con las que se prueba el núcleo. Maven ejecuta las pruebas desde {@code back/}. */
final class Descriptions {
    private Descriptions() {
    }

    /** El mismo archivo que carga la interfaz. */
    static String ticTacToe() throws IOException {
        return read("../front/juegos/gato.gdl");
    }

    static String defectiveTicTacToe() throws IOException {
        return read("../front/juegos/gato_defectuoso.gdl");
    }

    /** Juego de la resta, como aparece en el capítulo 4 del reporte. */
    static String subtraction() throws IOException {
        return read("src/test/resources/resta.gdl");
    }

    /** Juego por turnos con un tablero distinto al del Gato. */
    static String rastro() throws IOException {
        return read("src/test/resources/rastro.gdl");
    }

    private static String read(String path) throws IOException {
        return Files.readString(Path.of(path)).replace("\r\n", "\n");
    }
}
