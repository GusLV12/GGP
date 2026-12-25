import os
import tkinter as tk
from dataclasses import dataclass
from tkinter import messagebox

from . import tema as T
from .canal import CanalJSON
from .demostracion import Demostracion
from .visual import Visual
from .vista_evaluacion import VistaEvaluacion
from .vista_partida import VistaConfigurar, VistaPartida
from .vista_reglas import VistaReglas


@dataclass
class Juego:
    visual: Visual
    roles: list


ALTO_VISTA = 660


def conectar():
    """El núcleo indicado en GGP_NUCLEO o, si no hay, la demostración grabada."""
    comando = os.environ.get("GGP_NUCLEO", "").strip()
    return CanalJSON(comando) if comando else Demostracion()


class Navegacion(tk.Canvas):
    """Opción de la barra lateral, con su icono dibujado."""

    def __init__(self, padre, nombre, icono, orden):
        super().__init__(padre, height=T.px(50), width=T.px(190), bg=T.LATERAL, highlightthickness=T.px(2),
                         highlightbackground=T.LATERAL, highlightcolor=T.TINTA, cursor="hand2", takefocus=1)
        self.nombre, self.icono, self.activa = nombre, icono, False
        for evento in ("<Button-1>", "<Return>", "<space>"):
            self.bind(evento, lambda _: orden())
        self.bind("<Enter>", lambda _: self.activa or self.configure(bg=T.LATERAL_ACTIVO))
        self.bind("<Leave>", lambda _: self.activar(self.activa))
        self.activar(False)

    def activar(self, si):
        self.activa = si
        self.configure(bg=T.AZUL if si else T.LATERAL)
        self.delete("all")
        p, c, y = T.px, T.SOBRE_AZUL if si else T.ICONO, T.px(26)
        if self.icono == "documento":
            self.create_polygon(p(19), y - p(11), p(31), y - p(11), p(37), y - p(5), p(37), y + p(11),
                                p(19), y + p(11), fill="", outline=c, width=p(2))
            for dy in (-2, 2, 6):
                self.create_line(p(23), y + p(dy), p(33), y + p(dy), fill=c, width=p(1.5))
        elif self.icono == "jugar":
            self.create_polygon(p(20), y - p(11), p(38), y, p(20), y + p(11), fill=c)
        else:
            for i, alto in enumerate((10, 16, 22)):
                self.create_rectangle(p(17 + 8 * i), y + p(11 - alto), p(22 + 8 * i), y + p(11), fill=c, outline="")
        self.create_text(p(58), y, anchor="w", text=self.nombre, font=T.fuente(T.DESTACADO), fill=T.SOBRE_AZUL if si else T.TINTA)


class App(tk.Tk):
    def __init__(self, canal=None):
        super().__init__()
        T.preparar(self)
        self.title("GGP · General Game Player")
        T.acomodar(self, 1280, 800, 1080, 720)
        self.canal, self.juego, self.en_partida = canal or conectar(), None, False

        lateral = tk.Frame(self, bg=T.LATERAL)
        lateral.pack(side="left", fill="y")
        T.texto(lateral, "GGP", T.TITULO, True).pack(anchor="w", padx=T.px(20), pady=(T.px(14), T.px(18)))
        self.secciones = {}
        for clave, nombre, icono in (("reglas", "Reglas", "documento"), ("partida", "Partida", "jugar"),
                                     ("evaluacion", "Evaluación", "barras")):
            n = self.secciones[clave] = Navegacion(lateral, nombre, icono, lambda c=clave: self.ir(c))
            n.pack(padx=T.px(10), pady=T.px(2))

        centro = T.marco(self)
        centro.pack(side="left", fill="both", expand=True, padx=T.px(26))
        T.linea(centro, color=T.AZUL, grosor=4).pack(fill="x", pady=(T.px(10), 0))
        pie = ("Demostración con datos grabados · Sin núcleo conectado", T.GRIS) if self.canal.simulado else \
            None if self.canal.disponible else ("No se pudo iniciar el núcleo · Revisa GGP_NUCLEO", T.ROJO)
        if pie:
            T.texto(centro, pie[0], T.NOTA, color=pie[1], anchor="center").pack(side="bottom", fill="x", pady=T.px(8))
        # Las vistas están diseñadas para una ventana de 720 de alto; con menos (escala de 150 %), se desplazan.
        self.cuerpo = T.Desplazable(centro, alto_min=T.px(ALTO_VISTA))
        self.cuerpo.pack(fill="both", expand=True)
        self.area = self.cuerpo.contenido

        self.vistas = {"reglas": VistaReglas(self.area, self), "configurar": VistaConfigurar(self.area, self),
                       "partida": VistaPartida(self.area, self), "evaluacion": VistaEvaluacion(self.area, self)}
        self.ir("reglas")
        self.protocol("WM_DELETE_WINDOW", self.cerrar)
        self._atender()

    def _atender(self):
        self._sondeo = self.after(30, self._atender)  # primero: un fallo al responder no detiene el sondeo
        self.canal.atender()

    def cerrar(self):
        self.after_cancel(self._sondeo)
        self.canal.cerrar()
        self.destroy()

    # ---- navegación

    def ir(self, seccion):
        self._ver("configurar" if seccion == "partida" and not self.en_partida else seccion, seccion)

    def _ver(self, vista, seccion):
        for v in self.vistas.values():
            v.pack_forget()
        self.vistas[vista].pack(fill="both", expand=True)
        self.cuerpo.lienzo.yview_moveto(0)
        for clave, n in self.secciones.items():
            n.activar(clave == seccion)

    def mostrar_configuracion(self):
        """La partida abierta queda en pausa y se conserva hasta iniciar otra."""
        if self.en_partida:
            self.vistas["partida"].pausar()
        self.vistas["configurar"].actualizar()
        self._ver("configurar", "partida")

    # ---- juego activo

    def confirmar_descarte(self):
        """Cambiar o validar las reglas reinicia el núcleo: se pregunta si eso cuesta una partida."""
        return not (self.en_partida and self.vistas["partida"].sin_terminar()) or messagebox.askokcancel(
            "Descartar la partida", "Tienes una partida sin terminar. Si cambias o validas las reglas, se descarta.",
            parent=self, icon="warning", default="cancel")

    def usar_juego(self, visual, roles):
        self.juego = Juego(visual, roles)
        self.vistas["configurar"].cambiar_juego()

    def descartar_juego(self):
        self.vistas["partida"].abandonar()
        self.juego, self.en_partida = None, False
        self.vistas["configurar"].cambiar_juego()
        self.vistas["configurar"].actualizar()

    def iniciar_partida(self, humanos, presupuesto):
        self.en_partida = True
        self.vistas["partida"].iniciar(humanos, presupuesto)
        self.ir("partida")
