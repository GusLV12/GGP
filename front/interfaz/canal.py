"""Canal JSON con el núcleo: un proceso aparte, una solicitud y una respuesta por línea."""
import json
import os
import queue
import shlex
import subprocess
import sys
import threading
import time
from pathlib import Path

RAIZ = Path(__file__).resolve().parent.parent
JUEGOS = RAIZ / "juegos"
CERRADO = "El núcleo se cerró. Reinicia la aplicación."
ESPERA = 30_000  # ms para responder cuando la solicitud no fija otro límite


class _Proceso:
    """El núcleo y sus dos hilos: ni leer ni escribir en la tubería detiene la ventana."""

    def __init__(self, comando):
        if isinstance(comando, str) and os.name != "nt":
            comando = shlex.split(comando)  # Windows separa la línea por su cuenta y respeta las comillas
        self.entrada, self.salida = queue.Queue(), queue.Queue()
        self.popen = subprocess.Popen(
            comando, stdin=subprocess.PIPE, stdout=subprocess.PIPE, encoding="utf-8", errors="replace", bufsize=1,
            creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
        self.hilos = [threading.Thread(target=f, daemon=True) for f in (self._leer, self._escribir)]
        for h in self.hilos:
            h.start()

    def _leer(self):
        for linea in self.popen.stdout:
            try:
                r = json.loads(linea)
            except json.JSONDecodeError:
                r = None
            if isinstance(r, dict) and isinstance(r.get("id"), int):
                self.salida.put(r)
            else:
                print("Respuesta no válida del núcleo:", linea, file=sys.stderr)
        self.salida.put(None)

    def _escribir(self):
        try:
            for linea in iter(self.entrada.get, None):
                self.popen.stdin.write(linea + "\n")
                self.popen.stdin.flush()
        except OSError:
            pass  # el proceso terminó: el hilo lector lo avisa
        try:
            self.popen.stdin.close()
        except OSError:
            pass

    def cerrar(self, espera):
        self.entrada.put(None)
        try:
            self.popen.wait(timeout=espera)
        except subprocess.TimeoutExpired:
            self.popen.kill()
            self.popen.wait()
        for h in self.hilos:
            h.join(timeout=1)
        self.popen.stdout.close()


class CanalJSON:
    """`solicitar` nunca bloquea; `atender` entrega las respuestas en el hilo que la llama."""
    simulado, esperada = False, None

    def __init__(self, comando):
        self._comando = comando
        self._pendientes, self._id, self._carga = {}, 0, None
        self._cerrado = None  # motivo por el que ya no se puede usar el núcleo
        self._arrancar()

    @property
    def disponible(self):
        return self._cerrado is None

    def _arrancar(self):
        try:
            self._proceso = _Proceso(self._comando)
        except (OSError, ValueError) as e:  # no existe, no es ejecutable o tiene comillas sin cerrar
            self._proceso = None
            comando = self._comando if isinstance(self._comando, str) else " ".join(self._comando)
            self._cerrado = (f"No se pudo iniciar el núcleo con «{comando}»: {getattr(e, 'strerror', None) or e}. "
                             "Corrige GGP_NUCLEO y reinicia la aplicación.")

    def solicitar(self, op, al_responder, al_fallar, limite_ms=ESPERA, **datos):
        if self._cerrado:
            al_fallar(self._cerrado)
            return
        self._id += 1
        linea = json.dumps({"id": self._id, "op": op} | datos, ensure_ascii=False)
        if op == "cargar":
            self._carga = (self._id, linea)
        self._enviar(self._id, linea, (al_responder, al_fallar, limite_ms))

    def _enviar(self, ident, linea, pendiente):
        self._pendientes[ident] = (*pendiente, time.monotonic() + pendiente[2] / 1000)
        self._proceso.entrada.put(linea)

    def atender(self):
        while self._proceso:
            try:
                r = self._proceso.salida.get_nowait()
            except queue.Empty:
                break
            if r is None:
                self._cerrado = CERRADO
                self._fallar(CERRADO)
                return
            responder, fallar, *_ = self._pendientes.pop(r["id"], (None, None))
            if responder and r.get("ok") and "datos" in r:
                responder(r["datos"])
            elif fallar:
                fallar(str(r.get("error") or "") or "El núcleo envió una respuesta incompleta.")
        ahora = time.monotonic()
        vencido = next((i for i, p in self._pendientes.items() if p[3] < ahora), None)
        if vencido is not None:
            self._reiniciar(vencido)

    def _reiniciar(self, vencido):
        """Un núcleo que no responde no puede atender nada más: se sustituye y recupera las reglas."""
        self._proceso.cerrar(espera=0)
        self._arrancar()
        if not self.disponible:
            self._fallar(self._cerrado)
            return
        limite = self._pendientes[vencido][2]
        if self._carga and self._carga[0] == vencido:
            self._carga = None
        # Una validación que esperaba detrás de la solicitud vencida conserva su respuesta.
        carga = self._pendientes.pop(self._carga[0], None) if self._carga else None
        self._fallar(f"Tiempo agotado: el núcleo no respondió en {limite} ms y se reinició.")
        if carga:
            self._enviar(*self._carga, carga[:3])
        elif self._carga:
            self._proceso.entrada.put(self._carga[1])

    def _fallar(self, mensaje):
        pendientes, self._pendientes = self._pendientes, {}
        for _, fallar, *_ in pendientes.values():
            fallar(mensaje)

    def cerrar(self):
        if self._proceso:
            self._proceso.cerrar(espera=1)
