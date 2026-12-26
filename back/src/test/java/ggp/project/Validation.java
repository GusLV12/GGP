package ggp.project;

import static org.junit.jupiter.api.Assertions.assertTrue;

import ggp.interpreter.Diagnostic;
import ggp.interpreter.Interpreter;
import ggp.interpreter.InvalidDescriptionException;
import ggp.interpreter.Program;
import java.util.List;

/** Valida textos en las pruebas y escribe cada error como «línea:columna mensaje». */
final class Validation {
    private Validation() {
    }

    static Program validate(String text) throws InvalidDescriptionException {
        return Interpreter.validate(Interpreter.parse(Interpreter.tokenize(text)));
    }

    /** Errores de la validación, o una lista vacía si la descripción es válida. */
    static List<String> errors(String text) {
        try {
            validate(text);
            return List.of();
        } catch (InvalidDescriptionException e) {
            assertTrue(e.diagnostics().stream().allMatch(d -> d.level() == Diagnostic.Level.STATIC), e.getMessage());
            return e.diagnostics().stream().map(d -> d.line() + ":" + d.column() + " " + d.message()).toList();
        }
    }
}
