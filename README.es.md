# GGP: General Game Player

[English](README.md) | Español

Trabajo Terminal 2027-A178, Escuela Superior de Cómputo (ESCOM), Instituto Politécnico Nacional (IPN), México.

**Desarrollo de un General Game Player (GGP) utilizando un lenguaje de descripción de reglas para juegos de información perfecta**

## Descripción

Un General Game Player es un agente que puede jugar juegos distintos sin que se le programe cada uno: recibe las reglas en un archivo y, a partir de ellas, decide qué jugar.

Este proyecto propone diseñar e implementar un GGP para juegos discretos, deterministas, por turnos y de información perfecta. Las reglas de cada juego se escriben en GDL (Game Description Language) y quedan separadas del motor de decisión. A partir de ese archivo, el sistema deberá:

1. Interpretar y validar las reglas.
2. Construir una representación interna del juego.
3. Generar los movimientos legales y aplicar las transiciones.
4. Reconocer los estados terminales y su utilidad.
5. Elegir acciones con búsqueda Minimax y poda alfa-beta.

Se validará con el Gato, como caso funcional completo, y con el Ajedrez, como caso de mayor complejidad. El cambio de juego debe depender solo del archivo de reglas, sin modificar el núcleo.

## Estado

Proyecto en desarrollo.

| Componente | Tecnología | Estado |
| --- | --- | --- |
| Interfaz (`front/`) | Python con Tkinter | Funciona con una demostración grabada |
| Intérprete (`back/`) | Java | Lee y valida las reglas, y responde qué puede hacer cada jugador, a dónde lleva una jugada y quién gana |
| Exploración completa del juego y motor de decisión | Java | Pendiente |
| Evaluador | Python, python-chess y Stockfish | Pendiente |

La interfaz todavía no está conectada al núcleo, así que no valida reglas ni juega por sí misma: muestra partidas y resultados de ejemplo. Aún no hay resultados experimentales del agente.

## Estructura

| Ruta | Contenido |
| --- | --- |
| `front/interfaz/` | Ventana, vistas y canal JSON hacia el núcleo |
| `front/juegos/` | Descripciones de juegos en GDL |
| `front/visuales/` | Cómo se dibuja cada juego |
| `front/datos/` | Demostración, bancos de evaluación y datos de ejemplo |
| `back/` | Núcleo en Java, con Maven |
| [`BITACORA.md`](BITACORA.md) | Avances, pruebas y su relación con el cronograma |

## Cómo ejecutar la interfaz

Requiere Python con Tkinter. Se probó con Python 3.12 en Windows 11 y no necesita instalar paquetes. Desde la raíz del proyecto:

```powershell
cd front
python -m interfaz
```

## Cómo revisar un archivo de reglas

Requiere JDK 21 y Maven. Revisa la forma de las reglas y si tienen sentido como juego, y señala la línea y la columna de cada error. Los errores de forma, como un paréntesis faltante, se informan de uno en uno. Si el archivo es correcto, muestra los jugadores, el estado inicial y las acciones que puede elegir cada uno. Desde la raíz del proyecto:

```powershell
cd back
mvn test
java -cp target/classes ggp.Main ../front/juegos/gato.gdl
```

## Autores

- Edgar Sánchez Catarino
- Gustavo Linares Villegas

Director: Dr. en C. Enrique Escalante Notario
