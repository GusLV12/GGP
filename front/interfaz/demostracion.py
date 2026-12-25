"""Datos grabados para recorrer las pantallas sin núcleo. Aquí no se revisan reglas ni se juega."""
import hashlib
import json

from .canal import RAIZ

GRABADO = json.loads((RAIZ / "datos" / "demostracion.json").read_text(encoding="utf-8"))


class Demostracion:
    """Se usa igual que `CanalJSON`, pero contesta con lo que hay en `datos/demostracion.json`."""
    simulado = True

    def __init__(self):
        self._cola, self._partida, self._paso = [], [], 0

    @property
    def esperada(self):
        """Única acción que continúa la partida grabada."""
        siguiente = self._partida[self._paso + 1:]
        return siguiente[0]["accion"] if siguiente else None

    def solicitar(self, op, al_responder, al_fallar, limite_ms=None, **datos):
        self._cola.append((op, al_responder, al_fallar, datos))

    def atender(self):
        cola, self._cola = self._cola, []
        for op, responder, fallar, datos in cola:
            try:
                r = self.contestar(op, **datos)
            except ValueError as e:
                fallar(str(e))
            else:
                responder(r)

    def contestar(self, op, texto=None, accion=None, presupuesto_ms=None):
        if op == "cargar":
            huella = hashlib.sha256(texto.encode("utf-8")).hexdigest()
            grabado = next((g for g in GRABADO.values() if g["sha256"] == huella), None)
            if not grabado:
                raise ValueError("La demostración solo reconoce los archivos originales de «juegos». "
                                 "Para validar otros hay que conectar el núcleo.")
            self._partida = grabado["partida"]
            return grabado["carga"]
        if op == "iniciar":
            self._paso = 0
        elif self.esperada is None or accion not in (None, self.esperada):
            raise ValueError("Esa jugada no está en la demostración.")
        else:
            self._paso += 1
        paso = self._partida[self._paso]
        if op != "decidir":
            return paso["situacion"]
        return paso["situacion"] | {"accion": paso["accion"], "tiempo_ms": None, "nodos": None,
                                    "profundidad": None, "terminacion": "Jugada grabada"}

    def cerrar(self):
        pass
