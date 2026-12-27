# Bitácora del GGP (TT 2027-A178)

Relaciona lo realizado con el cronograma del reporte (Anexos). Las fechas son las reales, aunque un avance se adelante o se atrase.

## Cronograma

Corte: 24 de diciembre de 2026, día 146 de 334 (44 %). Los días suponen meses completos, porque el protocolo solo da meses.

| Clave | Actividad | Responsable | Periodo | Días | Quedan |
|---|---|---|---|---|---|
| E1 | Fundamentación del motor y representación matemática | Edgar | ago–oct | 92 | 0 |
| E2 | Reglas, validación y generación de movimientos | Edgar | nov–ene | 92 | 38 |
| E3 | Agente y optimización de la búsqueda | Edgar | feb–mar | 59 | 59 |
| E4 | Integración del motor base | Edgar | feb–mar | 59 | 59 |
| E5 | Archivo de descripción de Ajedrez | Edgar | abr | 30 | 30 |
| G1 | Estado del arte y definición del problema | Gustavo | ago–oct | 92 | 0 |
| G2 | Árboles de búsqueda y función heurística | Gustavo | oct–ene | 123 | 38 |
| G3 | Experimentos de rendimiento | Gustavo | feb–mar | 59 | 59 |
| G4 | Análisis estadístico y conclusiones | Gustavo | abr | 30 | 30 |
| C1 | Capítulos técnicos y manuales | Ambos | abr–may | 61 | 61 |
| C2 | Revisión final y defensa | Ambos | jun | 30 | 30 |
| UI | Interfaz (no está en el cronograma) | Por asignar | Por asignar | | |

Actividades simultáneas entre los dos:

| Ago | Sep | Oct | Nov | Dic | Ene | Feb | Mar | Abr | May | Jun |
|---|---|---|---|---|---|---|---|---|---|---|
| 2 | 2 | 3 | 2 | 2 | 2 | 3 | 3 | 4 | 2 | 2 |

## Plan propuesto (sin acordar)

En el diagrama, las barras rojas son los periodos del protocolo; las demás, las entregas propuestas.

```mermaid
gantt
    title Cronograma del GGP, back y front
    dateFormat YYYY-MM-DD
    inclusiveEndDates
    axisFormat %m/%Y
    tickInterval 1month
    section Back
    Reglas, validación y movimientos (E2) :crit, 2026-11-01, 2027-01-31
    Léxico y gramática :2026-12-25, 2027-01-03
    Validación de reglas :2027-01-04, 2027-01-13
    Intérprete :2027-01-14, 2027-01-22
    Generador de estados :2027-01-23, 2027-01-31
    Agente e integración (E3 y E4) :crit, 2027-02-01, 2027-03-31
    Motor alfa-beta y heurística :2027-02-01, 2027-02-28
    Canal JSON y coordinador :2027-02-08, 2027-03-15
    Archivo de Ajedrez (E5) :crit, 2027-04-01, 2027-04-30
    Escribir y contrastar ajedrez.gdl :2027-03-16, 2027-04-15
    section Front
    Pantallas, demostración y auditorías :done, 2026-12-11, 2026-12-24
    Corregir los errores de la revisión :2026-12-25, 2027-01-03
    Pendientes de la V4 :2027-01-04, 2027-01-31
    Conectar el núcleo real :2027-02-15, 2027-03-15
    Ejecutar y mostrar evaluaciones :2027-03-01, 2027-03-31
    Ajedrez completo en el tablero :2027-04-01, 2027-04-15
    section Evaluación y documento
    Búsqueda y heurística, diseño (G2) :crit, 2026-11-01, 2027-01-31
    Fijar parámetros y protocolo de medición :2027-01-04, 2027-01-31
    Experimentos (G3) :crit, 2027-02-01, 2027-03-31
    Evaluador y banco del Gato :2027-02-01, 2027-02-28
    Medir el Gato :2027-03-01, 2027-03-31
    Preparar los casos de Ajedrez :2027-03-16, 2027-04-08
    Análisis y conclusiones (G4) :crit, 2027-04-01, 2027-04-30
    Primera jugada y agente aleatorio :2027-04-16, 2027-04-22
    20 partidas contra Stockfish :2027-04-16, 2027-04-30
    Capítulos técnicos y manuales (C1) :crit, 2027-04-01, 2027-05-31
    Capítulo 6, Desarrollo :2027-04-01, 2027-04-20
    Capítulo 7, Pruebas :2027-04-21, 2027-05-10
    Manual de usuario :2027-05-01, 2027-05-15
    Capítulo 8, Conclusiones, y anexos :2027-05-11, 2027-05-31
    Revisión final y defensa (C2) :crit, 2027-06-01, 2027-06-30
    Corregir el documento :2027-06-01, 2027-06-15
    Presentación, demostración y ensayo :2027-06-10, 2027-06-30
    section Hitos
    H1 Léxico y gramática :milestone, 2027-01-03, 1d
    H2 Validación de reglas :milestone, 2027-01-13, 1d
    H3 Intérprete :milestone, 2027-01-22, 1d
    H4 Generador de estados :milestone, 2027-01-31, 1d
    H5 Motor alfa-beta :milestone, 2027-02-28, 1d
    H6 Front con el núcleo real :milestone, 2027-03-15, 1d
    H7 Resultados del Gato :milestone, 2027-03-31, 1d
    H8 ajedrez.gdl :milestone, 2027-04-15, 1d
    H9 Resultados contra Stockfish :milestone, 2027-04-30, 1d
```

### Hitos

Un hito es un commit importante, con etiqueta `hito-<n>-<nombre>`. Necesita al menos una prueba del proyecto que pase.

| Hito | Entrega | Fecha prevista | Actividad | Prueba del proyecto |
|---|---|---|---|---|
| H1 | Léxico y gramática | 2027-01-03 | E2 | RA-01 y RA-02 |
| H2 | Validación de reglas | 2027-01-13 | E2 | RA-03 a RA-08 y las 11 descripciones defectuosas |
| H3 | Intérprete | 2027-01-22 | E2 | RA-09 y RA-10 con el juego de la resta y el Gato |
| H4 | Generador de estados | 2027-01-31 | E2 | Los 5 478 estados del Gato |
| H5 | Motor alfa-beta | 2027-02-28 | E3 | 100 % de decisiones óptimas en el Gato |
| H6 | Front con el núcleo real | 2027-03-15 | E4 | Partida de Gato completa con el núcleo real |
| H7 | Resultados del Gato | 2027-03-31 | G3 | Calidad y 95 % de las jugadas en 1.1 s o menos |
| H8 | ajedrez.gdl | 2027-04-15 | E5 | Coincidencia con python-chess |
| H9 | Resultados contra Stockfish | 2027-04-30 | G3 | 20 partidas registradas |

## Velocidad del intérprete

Medida el 26 de diciembre de 2026 con `ggp.project.PerformanceReport`, en el equipo de desarrollo y con partidas al azar. Los tiempos cambian según el equipo y sirven para comparar versiones.

| Juego | Cargar (ms) | Consultar un estado (µs) | Obtener el siguiente (µs) | Partidas por segundo |
|---|---|---|---|---|
| Resta | 0.13 | 2.7 | 1.8 | 82 000 |
| Gato | 0.10 | 8.7 | 7.7 | 7 700 |
| Rastro | 0.17 | 34.2 | 6.2 | 2 100 |

## Registro

Tipos de prueba: P, del proyecto; E, revisión de errores; A, de avance; D, dummy. Solo P se sube a Git y solo P cuenta como evidencia del sistema.

| Fecha | Actividad | Qué se hizo | Pruebas | Tipo |
|---|---|---|---|---|
| 2026-12-11 | UI | Vistas de los mockups y canal JSON | 16 pasan | A, D |
| 2026-12-11 | UI | Tiempo agotado, percentil 95, violaciones y carga prevista | 25 pasan | A, D |
| 2026-12-11 | UI | Se retiró el núcleo simulado; quedó una demostración grabada | 21 pasan | A, D |
| 2026-12-23 | UI | Estilo y textos largos | 24 pasan | A, E |
| 2026-12-23 | UI | Auditoría P1: foco y tamaño de la ventana | 27 pasan | E |
| 2026-12-23 | UI | Auditoría P1: errores, estados, tableros y partida conservada | 34 pasan | E, D |
| 2026-12-23 | UI | Auditoría P2: teclado, barras, rueda y coronación | 39 pasan | E, D |
| 2026-12-23 | UI | Auditoría P3: última jugada, icono y alto contraste | 41 pasan | E, D |
| 2026-12-24 | UI | El front pasó a `GGP/front` | 41 pasan | A, D |
| 2026-12-24 | E2 | Entorno de Java listo: JDK 21, Maven y JUnit | 1 pasa, en un proyecto de prueba | D |
| 2026-12-24 | UI | Revisión del front: seis errores confirmados, sin corregir | 6 fallas reproducidas | E |
| 2026-12-25 | C1 | README del proyecto en inglés y en español; primer commit en GitHub | 41 pasan | A, D |
| 2026-12-25 | C1 | Bitácora y configuración de Git en el repositorio | 41 pasan | A, D |
| 2026-12-25 | UI | Revisión del front antes de subirlo: los seis errores siguen y aparece otro, con rutas entre comillas | 7 fallas reproducidas | E |
| 2026-12-25 | UI | Siete errores corregidos y README del front actualizado | 49 pasan | E, D |
| 2026-12-25 | E2 | Léxico y gramática de GDL en Java, con línea y columna del error (RA-01 y RA-02, hito H1) | 59 de 59 pasan con `mvn test` | P |
| 2026-12-25 | E2 | Revisión contra el reporte: se corrigió la comparación de términos y la lectura de archivos con BOM | 2 fallas reproducidas; ya pasan | E |
| 2026-12-25 | E2 | Segunda auditoría: 43 casos del léxico escritos a mano y 60 000 textos contra otra implementación en Python. Se corrigió un aviso engañoso cuando una regla va dentro de otra lista | 0 diferencias en el léxico; 1 falla reproducida, ya pasa | E |
| 2026-12-25 | E2 | Validación, bloque 1: nombres usados siempre igual, palabras de otros dialectos y separación de los `or` (RA-03 y RA-04) | 74 de 74 pasan con `mvn test` | P |
| 2026-12-25 | E2 | Auditoría del bloque 1: se limitó el total de condiciones que pueden salir de los `or` | 1 falla reproducida; ya pasa | E |
| 2026-12-25 | E2 | Validación, bloque 2: cada variable toma su valor de una condición positiva (RA-05) | 80 de 80 pasan con `mvn test` | P |
| 2026-12-25 | E2 | Validación, bloque 3: estratos, recursión y uso de las palabras reservadas (RA-06 a RA-08, hito H2). Se rechazan las 11 descripciones defectuosas del reporte | 97 de 97 pasan con `mvn test` | P |
| 2026-12-25 | E2 | Auditoría de H2: 139 509 programas contra otra implementación en Python y fallas a propósito. Se corrigió el tiempo de revisión de reglas muy grandes y que confundir `next` con `true` señalara también reglas correctas | 0 diferencias; 2 fallas reproducidas, ya pasan | E |
| 2026-12-25 | E2 | Intérprete, bloque 1: deducción de hechos por estratos | 107 de 107 pasan con `mvn test` | P |
| 2026-12-26 | E2 | Intérprete, bloques 2 y 3: carga del juego, acciones legales, estado siguiente, fin y resultado (RA-09 y RA-10, hito H3). Coincide con la tabla completa de la resta y con los ejemplos del Gato del reporte | 122 de 122 pasan con `mvn test` | P |
| 2026-12-26 | E2 | Auditoría de H3: 38 418 programas contra otra implementación en Python y fallas a propósito. Se corrigieron los códigos hash de los estados, que casi siempre se repetían | 0 diferencias; 1 falla reproducida, ya pasa | E |
| 2026-12-26 | E2 | Auditoría conjunta de H1, H2 y H3: 124 503 descripciones, del texto a la partida. Se corrigieron dos mensajes del programa de terminal | 0 errores inesperados; 2 fallas reproducidas, ya pasan | E |

Las entradas de tipo P son las del léxico, la gramática, la validación y el intérprete. Faltan la exploración completa del juego y el motor. Tres pruebas del front pueden llegar a serlo: `test_percentil_y_profundidad`, `test_carga_prevista` y `test_revisar_respuestas` (RA-11 y RA-12).
