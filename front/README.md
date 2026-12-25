# Prototipo de interfaz del GGP (TT 2027-A178)

Interfaz en Python con Tkinter, según el capítulo de Diseño del reporte y sus mockups.
No requiere instalar paquetes. Se ejecuta desde esta carpeta.

```powershell
python -m interfaz
```

## Qué incluye y qué no

Esta carpeta es solo el front. No tiene intérprete, motor, reglas de los juegos ni evaluador.

Sin un núcleo conectado, las pantallas muestran `datos/demostracion.json`:

- Reconoce los tres archivos originales de `juegos/`: uno aceptado, uno rechazado y uno
  provisional. Con cualquier otro avisa que hace falta el núcleo; no revisa nada.
- Reproduce una partida de Gato y una de Ajedrez jugada por jugada. Las jugadas son
  guiones, no decisiones de un agente; por eso no llevan tiempo, nodos ni profundidad.
- Si un rol es humano, solo acepta la jugada grabada y dice cuál es.
- Los resultados de evaluación son los datos de ejemplo del mockup. «Preparar ejecución»
  calcula la carga, pero no ejecuta. Los bancos y criterios están en `datos/bancos.json`.

Cuando exista el núcleo se conecta así, sin cambiar la interfaz:

```powershell
$env:GGP_NUCLEO = "java -jar nucleo.jar"; python -m interfaz
```

Si una ruta tiene espacios, va entre comillas dobles:

```powershell
$env:GGP_NUCLEO = '"C:\Program Files\Java\bin\java.exe" -jar nucleo.jar'; python -m interfaz
```

Si el comando no se puede ejecutar, la interfaz abre de todos modos y lo avisa al pie de la
ventana. Para volver a la demostración se borra la variable: `Remove-Item Env:GGP_NUCLEO`.

## Estilo

Escala de letra por función en `interfaz/tema.py` (`TITULO` … `NOTA`); no se escriben tamaños sueltos.
Los textos de una línea que pueden ser largos (título, archivo, turno, fichas) se acortan con «…»
en lugar de empujar a sus vecinos. La ventana se ajusta al espacio útil de la pantalla; si queda menos
del alto de diseño (`ALTO_VISTA` en `interfaz/app.py`), la vista se desplaza.

Si Windows está en alto contraste al abrir la app, los colores salen de ese tema. El tablero de Ajedrez
conserva los suyos, para no confundir blancas con negras.

## Canal JSON (propuesta)

Una solicitud y una respuesta por línea, en UTF-8, por entrada y salida estándar.

| `op` | Datos | Respuesta en `datos` |
| --- | --- | --- |
| `cargar` | `texto` | `aceptada`, `diagnosticos`, `comprobaciones`, `roles`, `resumen`, `jugable`, `provisional`, `sin_comprobar` |
| `iniciar` | | situación |
| `aplicar` | `accion` | situación |
| `decidir` | `presupuesto_ms` | `accion`, `tiempo_ms`, `nodos`, `profundidad`, `terminacion` y la situación resultante |

Situación: `estado` (fluents), `turno`, `legales`, `terminal`, `utilidades`.

Si a una respuesta le falta un campo o trae otro tipo de dato, la interfaz la rechaza y dice cuál.
Las formas aceptadas están en `revisar_carga` (`interfaz/vista_reglas.py`) y `revisar`
(`interfaz/vista_partida.py`):

| Campo | Forma |
| --- | --- |
| `aceptada`, `jugable`, `provisional`, `terminal` | booleano |
| `roles`, `sin_comprobar`, `estado`, `legales` | lista de textos; para jugar, uno o dos roles |
| `diagnosticos` | lista de `{nivel, mensaje, linea, columna}`; `linea` puede ser `null` |
| `comprobaciones` | lista de `{nombre, estado}`; `estado` es `correcta`, `error` o `simulada`; `nombre` es `Roles`, `Estado inicial`, `Acciones y transición` o `Terminalidad y utilidades` |
| `resumen` | `{sentencias, acciones, hechos_iniciales, reglas_terminal}`; no se envía si la descripción no se pudo leer |
| `turno`, `terminacion` | texto o `null` |
| `utilidades` | objeto de rol a entero de 0 a 100; `null` si no ha terminado |
| `tiempo_ms`, `nodos`, `profundidad` | número no negativo o `null` |

Si la descripción se rechaza, `roles` y `provisional` pueden faltar, salvo que se envíe `resumen`.

- `sin_comprobar` lista lo que el intérprete no revisó. Mientras no esté vacía, la interfaz
  habla de revisión parcial y no de descripción aceptada.
- `profundidad` se cuenta en medias jugadas desde la raíz; es `null` si no hubo búsqueda.
- `decidir` debe responder dentro de `presupuesto_ms`. Si tarda más, la interfaz lo avisa; si
  pasa otro segundo sin respuesta, interrumpe la partida, reinicia el núcleo y le reenvía
  las reglas. Las demás operaciones tienen 30 s.
- La interfaz interrumpe la partida si el rol en turno no tiene acciones legales, si falta
  una utilidad entera de 0 a 100 al terminar o si la acción elegida no era legal. Las
  violaciones que no se ven en la situación, como un rol sin acciones que no está en
  turno, debe informarlas el núcleo con `ok: false`.

```json
{"id": 4, "op": "aplicar", "accion": "(mark 1 1)"}
{"id": 4, "ok": true, "datos": {"estado": ["(cell 1 1 x)", "…"], "turno": "o", "legales": ["(mark 1 2)", "…"], "terminal": false, "utilidades": null}}
{"id": 5, "ok": false, "error": "Acción ilegal: (mark 1 1)"}
```

## Cómo se dibuja un juego

GDL no tiene palabras para tableros ni piezas. `visuales/<juego>.json` indica qué fluent
es una casilla y cómo se escribe cada acción; el nombre se toma del archivo de reglas
hasta el primer guion bajo. El tablero solo se usa si las casillas del estado coinciden
con las suyas: `gato_4x4.gdl` no se dibuja en el tablero de 3×3. Si no coinciden, o no hay
archivo, la partida muestra los hechos del estado como lista. `variantes` enumera los
archivos que llevan el mismo nombre que el juego. El núcleo nunca lee `visuales/`.
