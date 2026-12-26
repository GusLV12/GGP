package ggp.project;

import static ggp.project.Validation.errors;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import ggp.interpreter.InvalidDescriptionException;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Hito H2: las once descripciones defectuosas del capítulo 4 se rechazan, cada una por su motivo. */
class DefectiveDescriptionsTest {
    @Test
    void rejectsTheTwoMalformedOnes() {
        assertEquals("Sintáctico (línea 1, columna 1): Falta cerrar el paréntesis que se abre aquí",
                rejection("(<= (legal ?p noop) (role ?p)"));
        assertEquals("Sintáctico (línea 1, columna 7): «not» es una conectiva y no puede usarse aquí",
                rejection("(role not)"));
    }

    @Test
    void rejectsTheOnesWithInconsistentNames() {
        assertEquals(List.of("1:13 «cell» se usa aquí con 3 argumentos y en la línea 1 con 2 argumentos"),
                errors("(cell 1 1) (cell 1 1 b)"));
        assertEquals(List.of("1:2 «sees» pertenece a otro dialecto de GDL y no se admite"),
                errors("(sees x (cell 1 1 o))"));
    }

    @Test
    void rejectsTheUnsafeOnes() {
        assertEquals(List.of("1:12 «?p» no toma su valor de ninguna condición positiva"),
                errors("(<= (legal ?p noop) (not (true (control ?p))))"));
        assertEquals(List.of("1:11 «?a» no toma su valor de ninguna condición positiva",
                "1:14 «?b» no toma su valor de ninguna condición positiva"),
                errors("(<= (diff ?a ?b) (distinct ?a ?b))"));
    }

    @Test
    void rejectsTheOnesWithForbiddenDependencies() {
        assertEquals(List.of(
                "1:18 «turno_x» depende de que no se cumpla «turno_o», y «turno_o» depende de «turno_x»",
                "2:18 «turno_o» depende de que no se cumpla «turno_x», y «turno_x» depende de «turno_o»"),
                errors("(<= turno_x (not turno_o))\n(<= turno_o (not turno_x))"));
        assertEquals(List.of("1:23 En la recursión de «num», «?x» debe repetirse como argumento de la conclusión "
                + "o tomar su valor de una relación fuera del ciclo"), errors("(<= (num (s ?x)) (num ?x))"));
        assertEquals(List.of("1:21 «legal» no puede depender de «does»"),
                errors("(<= (legal o noop) (does x (mark 2 2)))"));
        assertEquals(List.of("1:25 «init» no puede depender de «true»"),
                errors("(<= (init (control o)) (true (control x)))"));
        assertEquals(List.of("1:6 «true» no puede ser la conclusión de una regla ni un hecho"),
                errors("(<= (true (control o)) (true (control x)))"));
    }

    private static String rejection(String text) {
        return assertThrows(InvalidDescriptionException.class, () -> Validation.validate(text)).getMessage();
    }
}
