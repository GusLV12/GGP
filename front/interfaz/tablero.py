import tkinter as tk
from tkinter import font as tkfont

from . import tema as T


class Tablero(tk.Canvas):
    """Dibuja cualquier estado a partir de su `Visual`. No conoce ningún juego."""

    def __init__(self, padre, al_elegir):
        super().__init__(padre, bg=padre["bg"], highlightthickness=0, width=1, height=1)
        self.al_elegir = al_elegir
        self.visual = None
        self.estado, self.legales, self.ultima, self.origen = [], [], None, None
        self.bind("<Configure>", lambda _: self.dibujar())
        self.bind("<Button-1>", self._clic)

    def mostrar(self, visual, estado, legales=(), ultima=None):
        """`legales` solo trae acciones cuando la persona puede elegir."""
        self.visual, self.estado, self.legales, self.ultima = visual, estado, list(legales), ultima
        self.origen = None
        self.dibujar()

    def dibujar(self):
        self.delete("all")
        if not (self.visual and self.visual.tablero):
            return
        t = self.visual.tablero
        filas, columnas = t["filas"], t["columnas"]
        eje = T.px(30)
        self.lado = min((self.winfo_width() - 2 * eje) / len(columnas), (self.winfo_height() - eje - 2) / len(filas))
        if self.lado < 8:
            return
        ajedrezado = t.get("ajedrezado")
        guia, guia_ultima = (T.GUIA, T.GUIA_ULTIMA) if ajedrezado else (T.AZUL, T.AZUL_OSCURO)
        arriba = t["ejes"]["columnas"] == "arriba"
        self.x0 = (self.winfo_width() - self.lado * len(columnas)) / 2
        self.y0 = eje if arriba else 1
        contenido = self.visual.contenido(self.estado)
        resaltadas = set(self.visual.casillas(self.ultima)) if self.ultima else set()
        destinos = {d for o, d in map(self.visual.casillas, self.legales) if o and o == self.origen}
        for i, f in enumerate(filas):
            y = self.y0 + i * self.lado
            self.create_text(self.x0 - eje / 2, y + self.lado / 2, text=f, font=T.fuente(T.LISTA), fill=T.TINTA)
            for j, c in enumerate(columnas):
                x, casilla = self.x0 + j * self.lado, (f, c)
                alterna = (i + j) % 2
                fondo = (T.CASILLA_OSCURA if alterna else T.CASILLA_CLARA) if ajedrezado \
                    else (T.PANEL if alterna else T.BLANCO)
                if casilla in resaltadas:
                    fondo = T.CASILLA_ULTIMA if ajedrezado else T.RESALTE
                self.create_rectangle(x, y, x + self.lado, y + self.lado, fill=fondo,
                                      outline="" if ajedrezado else T.GRIS)
                if casilla in resaltadas:
                    self._esquinas(x, y, guia_ultima)
                if casilla in contenido:
                    self._marca(x, y, contenido[casilla], t["dibujos"].get(contenido[casilla], {}),
                                T.PIEZA_OSCURA if ajedrezado else T.TINTA)
                if casilla in destinos:
                    r, cx, cy = self.lado * .09, x + self.lado / 2, y + self.lado / 2
                    self.create_oval(cx - r, cy - r, cx + r, cy + r, fill=guia, outline=T.PIEZA_CLARA if ajedrezado else T.BLANCO)
                if casilla == self.origen:
                    self.create_rectangle(x + 2, y + 2, x + self.lado - 2, y + self.lado - 2, outline=guia,
                                          width=T.px(3))
        fondo_y = self.y0 + self.lado * len(filas)
        self.create_rectangle(self.x0, self.y0, self.x0 + self.lado * len(columnas), fondo_y, outline=T.GRIS)
        for j, c in enumerate(columnas):
            self.create_text(self.x0 + (j + .5) * self.lado, eje / 2 if arriba else fondo_y + eje / 2, text=c,
                             font=T.fuente(T.LISTA), fill=T.TINTA)

    def _esquinas(self, x, y, color):
        """Marca la última jugada con forma y no solo con un tono: sobre una casilla clara apenas se distinguía."""
        g, largo = T.px(3), self.lado * .24
        a, b = g / 2 + 1, self.lado - g / 2 - 1
        for cx, cy, dx, dy in ((a, a, 1, 1), (b, a, -1, 1), (a, b, 1, -1), (b, b, -1, -1)):
            self.create_line(x + cx + dx * largo, y + cy, x + cx, y + cy, x + cx, y + cy + dy * largo, width=g,
                             fill=color, joinstyle="miter")

    def _marca(self, x, y, nombre, dibujo, tinta):
        l = self.lado
        if dibujo.get("forma") == "cruz":
            for a, b in ((.27, .73), (.73, .27)):
                self.create_line(x + a * l, y + .27 * l, x + b * l, y + .73 * l, width=l * .1, fill=tinta)
        elif dibujo.get("forma") == "circulo":
            self.create_oval(x + .27 * l, y + .27 * l, x + .73 * l, y + .73 * l, width=l * .09, outline=tinta)
        else:
            f, centro = ("Segoe UI Symbol", -round(l * .72)), (x + l / 2, y + l * .48)
            if "relleno" in dibujo:
                self.create_text(*centro, text=dibujo["relleno"], font=f, fill=T.PIEZA_CLARA)
            self.create_text(*centro, text=dibujo.get("texto", nombre), font=f, fill=tinta)

    def _menu(self, acciones):
        menu = tk.Menu(self, tearoff=0, font=T.fuente(T.CUERPO), bg=T.BLANCO, fg=T.TINTA, activebackground=T.AZUL,
                       activeforeground=T.SOBRE_AZUL)
        for a in acciones:
            menu.add_command(label=self.visual.accion(a), command=lambda a=a: self.al_elegir(a))
        return menu

    def _clic(self, ev):
        if not (self.legales and self.visual.tablero):
            return
        t = self.visual.tablero
        i, j = int((ev.y - self.y0) // self.lado), int((ev.x - self.x0) // self.lado)
        if not (0 <= i < len(t["filas"]) and 0 <= j < len(t["columnas"])):
            return
        casilla = (t["filas"][i], t["columnas"][j])
        pares = [(a, *self.visual.casillas(a)) for a in self.legales]
        elegidas = [a for a, o, d in pares if d == casilla and o == self.origen]
        if len(elegidas) == 1:
            self.al_elegir(elegidas[0])
            return
        if elegidas:  # por ejemplo, las piezas posibles al coronar
            self._menu(elegidas).tk_popup(ev.x_root, ev.y_root)
            return
        self.origen = casilla if any(o == casilla for _, o, _ in pares) else None
        self.dibujar()


class Hechos(tk.Frame):
    """El estado como lista de hechos, en las columnas que quepan, para juegos sin dibujo."""

    def __init__(self, padre):
        super().__init__(padre, bg=padre["bg"])
        self.titulo = T.texto(self, puntos=T.APARTADO, negrita=True)
        self.titulo.pack(anchor="w")
        self.nota = T.texto(self, puntos=T.NOTA, color=T.GRIS)
        self.nota.pack(fill="x", pady=(0, T.px(6)))
        T.ajustar_texto(self.nota)
        self.lista = T.Desplazable(self, lectura=True)
        self.lista.pack(fill="x")
        self.estado, self.reparto = [], None
        self.lista.lienzo.bind("<Configure>", lambda _: self.repartir(), add="+")

    def mostrar(self, estado, nota):
        self.estado, self.reparto = estado, None
        self.titulo.configure(text=f"Estado · {len(estado)} hecho{'' if len(estado) == 1 else 's'}")
        self.nota.configure(text=nota)
        self.repartir()

    def repartir(self):
        letra, ancho = T.fuente(T.CUERPO, familia="Consolas"), self.lista.lienzo.winfo_width()
        mayor = max(map(tkfont.Font(font=letra).measure, self.estado), default=0) + T.px(24)
        n = max(1, min(4, ancho // mayor))
        if (n, ancho) == self.reparto:
            return
        self.reparto = n, ancho
        caja, filas = self.lista.contenido, -(-len(self.estado) // n)
        for w in caja.winfo_children():
            w.destroy()
        for i in range(n):  # se lee hacia abajo, como en el archivo
            tk.Label(caja, text="\n".join(self.estado[i * filas:(i + 1) * filas]), font=letra, fg=T.TINTA, bg=caja["bg"],
                     justify="left", wraplength=max(ancho // n - T.px(8), 1)).pack(side="left", anchor="n", padx=(0, T.px(24)))
