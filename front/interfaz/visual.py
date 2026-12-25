"""Presentación de un juego: cómo dibujar sus fluents y cómo escribir sus acciones.

GDL no dice qué es un tablero. Ese dato vive en visuales/<juego>.json, fuera de las
reglas y del código; sin ese archivo, el estado se muestra como lista de hechos.
"""
import json
import string
from pathlib import Path

from .canal import RAIZ


def partes(termino):
    return termino.strip("()").split()


def _argumentos(texto):
    """Cuántos argumentos usa un formato como «{0}{1}–{2}{3}»."""
    return 1 + max((int(c) for _, c, *_ in string.Formatter().parse(texto) if c), default=-1)


class Visual:
    def __init__(self, ruta_reglas):
        base = Path(ruta_reglas).stem
        archivo = RAIZ / "visuales" / (base.split("_")[0] + ".json")
        datos = json.loads(archivo.read_text(encoding="utf-8")) if archivo.exists() else {}
        # Una variante conserva su propio nombre, aunque aproveche el dibujo del juego original.
        self.propio = base.replace("_", " ").capitalize()
        conocido = base == base.split("_")[0] or base in datos.get("variantes", ())
        self.nombre_dibujo = datos.get("nombre", self.propio)
        self.nombre = self.nombre_dibujo if conocido else self.propio
        self.tablero = datos.get("tablero")
        self.sin_tablero = "" if self.tablero else "Este juego no tiene tablero propio: se muestran los hechos de sus reglas."
        self._roles, self._acciones = datos.get("roles", {}), datos.get("acciones", {})

    def rol(self, r):
        return self._roles.get(r, r)

    def accion(self, a):
        nombre, *args = partes(a)
        texto = self._acciones.get(nombre, {}).get("texto")
        # Con más o menos argumentos que los previstos, abreviarla escondería parte de la acción.
        return texto.format(*args) if texto and _argumentos(texto) == len(args) else a

    def casillas(self, a):
        """(origen, destino) de una acción como pares (fila, columna); None si no aplica."""
        nombre, *args = partes(a)
        formato = self._acciones.get(nombre, {})
        return tuple(tuple(args[i] for i in formato[k]) if k in formato and max(formato[k]) < len(args) else None
                     for k in ("origen", "destino"))

    def corresponde(self, estado, legales):
        """¿El tablero puede mostrar todo lo que dice esta situación? Se decide por los hechos, no por el nombre."""
        t = self.tablero
        if not t:
            return True
        casillas = {(f, c) for f in t["filas"] for c in t["columnas"]}
        vistas, vacias = set(), False
        for hecho in estado:
            nombre, *args = partes(hecho)
            if nombre == t["fluent"]:
                if len(args) != 3 or (args[t["fila"]], args[t["columna"]]) not in casillas:
                    return False
                vistas.add((args[t["fila"]], args[t["columna"]]))
                vacias |= args[t["contenido"]] == t["vacio"]
        # Si las reglas declaran las casillas vacías, una que falte es que el tablero es más chico.
        if not vistas or (vacias and vistas != casillas):
            return False
        return all(c is None or c in casillas for a in legales for c in self.casillas(a))

    def sin_dibujo(self):
        """El mismo juego sin su presentación: hechos, roles y acciones como están en las reglas."""
        self.sin_tablero = f"El tablero de «{self.nombre_dibujo}» no corresponde a estas reglas: se muestran los hechos."
        self.nombre, self.tablero, self._roles, self._acciones = self.propio, None, {}, {}

    def contenido(self, estado):
        t, casillas = self.tablero, {}
        for hecho in estado:
            nombre, *args = partes(hecho)
            if nombre == t["fluent"] and args[t["contenido"]] != t["vacio"]:
                casillas[args[t["fila"]], args[t["columna"]]] = args[t["contenido"]]
        return casillas
