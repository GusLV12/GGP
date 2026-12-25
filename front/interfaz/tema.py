"""Colores, tipografía y controles comunes, tomados de los mockups aprobados."""
import ctypes
import sys
import tkinter as tk
from ctypes import wintypes
from tkinter import font as tkfont
from tkinter import ttk

AZUL, AZUL_OSCURO, AZUL_PRESIONADO, LATERAL, LATERAL_ACTIVO = "#005EF5", "#004BC4", "#003A99", "#E9F0F6", "#D9E4EF"
TINTA, GRIS, LINEA, PANEL, BLANCO = "#0B1030", "#5C6884", "#D3DCE8", "#F3F6FA", "#FFFFFF"
TONOS = {  # fondo, texto
    "neutro": ("#E4E8ED", TINTA), "aviso": ("#FFE4A6", TINTA), "info": ("#E9F2FD", "#3D4C6B"),
    "exito": ("#E2F7E8", "#0C5E22"), "error": ("#FDECEA", "#9B1C14"),
}
VERDE, ROJO, ICONO, DESACTIVADO, CABECERA = "#1E9040", "#B3261E", "#4A5470", "#7C879C", "#EDF0F4"
SOBRE_AZUL, PRESIONADO = BLANCO, LINEA  # texto sobre AZUL; fondo de un botón secundario al presionarlo
SELECCION, SOBRE_SELECCION, RESALTE = "#CFE0FB", TINTA, "#CFE0FB"
# Escala por función, en puntos. Pasos cercanos a 1.2 para que cada nivel se distinga sin gritar.
TITULO, ESTADO, SECCION, APARTADO, DESTACADO, LISTA, CUERPO, NOTA = 24, 19, 16, 14, 13, 12, 11, 10
# Un tablero ajedrezado no sigue el alto contraste: invertir la tinta confundiría blancas con negras.
CASILLA_CLARA, CASILLA_OSCURA, CASILLA_ULTIMA = "#E6EBF0", "#AEBECD", "#CFE0FB"
PIEZA_CLARA, PIEZA_OSCURA, GUIA, GUIA_ULTIMA = "#FFFFFF", "#0B1030", "#005EF5", "#004BC4"

_NORMAL = {n: v for n, v in globals().items() if n.isupper() and (isinstance(v, str) or n == "TONOS")}
_escala, alto_contraste = 1.0, False


def _colores_del_sistema():
    """(fondo, texto, selección, texto seleccionado, desactivado) si Windows está en alto contraste, o None."""
    if sys.platform != "win32":
        return None

    class HighContrast(ctypes.Structure):
        _fields_ = [("tamano", wintypes.UINT), ("banderas", wintypes.DWORD), ("esquema", wintypes.LPWSTR)]

    h, u = HighContrast(ctypes.sizeof(HighContrast)), ctypes.windll.user32
    if not u.SystemParametersInfoW(0x42, h.tamano, ctypes.byref(h), 0) or not h.banderas & 1:  # SPI_GETHIGHCONTRAST
        return None
    colores = (u.GetSysColor(i) for i in (5, 8, 13, 14, 17))  # vienen como 0x00BBGGRR
    return tuple(f"#{c & 255:02X}{c >> 8 & 255:02X}{c >> 16 & 255:02X}" for c in colores)


def _elegir_colores():
    """Los del mockup o, en alto contraste, los que la persona eligió en Windows. Se leen al abrir la aplicación."""
    global alto_contraste
    sistema = _colores_del_sistema()
    alto_contraste = sistema is not None
    globals().update(_NORMAL)
    if alto_contraste:
        fondo, tinta, seleccion, sobre, apagado = sistema
        globals().update(
            dict.fromkeys(("BLANCO", "PANEL", "LATERAL", "LATERAL_ACTIVO", "CABECERA", "PRESIONADO", "RESALTE"), fondo),
            **dict.fromkeys(("TINTA", "GRIS", "LINEA", "ICONO", "VERDE", "ROJO"), tinta),
            **dict.fromkeys(("AZUL", "AZUL_OSCURO", "AZUL_PRESIONADO", "SELECCION"), seleccion),
            SOBRE_AZUL=sobre, SOBRE_SELECCION=sobre, DESACTIVADO=apagado, TONOS=dict.fromkeys(TONOS, (fondo, tinta)))


def _icono(raiz, lado):
    """Un tablero de 2×2 sobre azul. Se dibuja aquí, a cada tamaño, para que no se vea borroso."""
    imagen, m = tk.PhotoImage(master=raiz, width=lado, height=lado), lado // 8
    imagen.put(_NORMAL["AZUL"], to=(0, 0, lado, lado))
    for color, i, j in (("#FFFFFF", 0, 0), ("#8DB8FF", 1, 0), ("#8DB8FF", 0, 1), ("#FFFFFF", 1, 1)):
        c = lado // 2 - m
        imagen.put(color, to=(m + i * c, m + j * c, m + (i + 1) * c, m + (j + 1) * c))
    return imagen


def preparar(raiz):
    global _escala
    _escala = raiz.winfo_fpixels("1i") / 96
    _elegir_colores()
    raiz.iconos = [_icono(raiz, n) for n in (64, 48, 32, 24, 16)]  # Tk no los conserva por su cuenta
    raiz.iconphoto(True, *raiz.iconos)
    raiz.configure(bg=BLANCO)
    raiz.bind_all("<MouseWheel>", _rueda)
    raiz.unbind_class("TCombobox", "<MouseWheel>")  # la rueda recorre la vista; no cambia el valor de una lista
    raiz.bind_all("<FocusIn>", _seguir_foco)
    raiz.option_add("*TCombobox*Listbox.font", fuente(CUERPO))
    e = ttk.Style(raiz)
    e.theme_use("clam")
    e.configure("TCombobox", padding=px(8), arrowsize=px(20), foreground=TINTA, background=BLANCO,
                fieldbackground=BLANCO, bordercolor=LINEA, lightcolor=BLANCO, darkcolor=BLANCO, arrowcolor=TINTA)
    e.map("TCombobox", fieldbackground=[("readonly", BLANCO)], foreground=[("disabled", DESACTIVADO if alto_contraste else GRIS), ("readonly", TINTA)],
          selectbackground=[("readonly", BLANCO)], selectforeground=[("readonly", TINTA)],
          bordercolor=[("focus", AZUL)])
    e.configure("Treeview", font=fuente(CUERPO), rowheight=px(34), background=BLANCO, fieldbackground=BLANCO,
                foreground=TINTA, bordercolor=LINEA, lightcolor=LINEA, darkcolor=LINEA)
    e.map("Treeview", bordercolor=[("focus", AZUL)])
    e.configure("Treeview.Cell", padding=(px(8), 0))
    e.configure("Treeview.Heading", font=fuente(CUERPO), padding=px(8), background=CABECERA, foreground=TINTA,
                relief="flat")
    e.map("Treeview", background=[("selected", SELECCION)], foreground=[("selected", SOBRE_SELECCION)])
    e.configure("TScrollbar", background=LINEA, troughcolor=PANEL, bordercolor=PANEL, arrowcolor=BLANCO if alto_contraste else GRIS,
                lightcolor=LINEA, darkcolor=LINEA)


def px(n):
    return round(n * _escala)


def area_util(raiz):
    """(x, y, ancho, alto) en px donde cabe el contenido de una ventana: sin barra de tareas ni marco."""
    if sys.platform != "win32":
        return 0, 0, raiz.winfo_screenwidth(), raiz.winfo_screenheight() - px(80)
    r, medida = wintypes.RECT(), ctypes.windll.user32.GetSystemMetrics
    ctypes.windll.user32.SystemParametersInfoW(0x30, 0, ctypes.byref(r), 0)  # SPI_GETWORKAREA
    borde = medida(33) + medida(92)  # marco para redimensionar y su relleno
    return r.left, r.top, r.right - r.left - 2 * borde, r.bottom - r.top - 2 * borde - medida(4)


def acomodar(raiz, ancho, alto, ancho_min, alto_min):
    """Centra la ventana con el tamaño pedido o, si no cabe en la pantalla, con el mayor que quepa."""
    x, y, libre_x, libre_y = area_util(raiz)
    a, h = min(px(ancho), libre_x), min(px(alto), libre_y)
    raiz.geometry(f"{a}x{h}+{x + (libre_x - a) // 2}+{y + (libre_y - h) // 2}")
    raiz.minsize(min(px(ancho_min), a), min(px(alto_min), h))


def fuente(puntos, negrita=False, familia="Segoe UI"):
    return (familia, puntos, "bold") if negrita else (familia, puntos)


def marco(padre, bg=None, **kw):
    return tk.Frame(padre, bg=bg or padre["bg"], **kw)


def texto(padre, contenido="", puntos=CUERPO, negrita=False, color=None, **kw):
    kw = {"anchor": "w", "justify": "left"} | kw
    return tk.Label(padre, text=contenido, font=fuente(puntos, negrita), fg=color or TINTA, bg=padre["bg"], **kw)


def linea(padre, vertical=False, color=None, grosor=1):
    lado = {"width": px(grosor)} if vertical else {"height": px(grosor)}
    return tk.Frame(padre, bg=color or LINEA, **lado)


def etiqueta(padre):
    """Distintivo de estado; se actualiza con `pintar`."""
    return tk.Label(padre, font=fuente(CUERPO), padx=px(16), pady=px(6))


def pintar(widget, contenido, tono):
    fondo, color = TONOS[tono]
    widget.configure(text=contenido, bg=fondo, fg=color)
    if alto_contraste:  # los tonos se igualan: el borde conserva la forma del aviso
        widget.configure(highlightthickness=px(1), highlightbackground=LINEA)


def aviso(padre):
    e = tk.Label(padre, font=fuente(NOTA), anchor="w", justify="left", padx=px(14), pady=px(10))
    ajustar_texto(e, px(28))
    return e


def recortar(contenido, letra, ancho, modo="final"):
    """Acorta con «…» lo que no cabe en `ancho` px. En medio para nombres de archivo, que difieren al final."""
    medir = tkfont.Font(font=letra).measure
    if ancho <= 1 or medir(contenido) <= ancho:
        return contenido
    bajo, alto = 0, len(contenido)
    while bajo < alto:  # mayor cantidad de caracteres que cabe
        n = (bajo + alto + 1) // 2
        corto = contenido[:n] + "…" if modo == "final" else contenido[:(n + 1) // 2] + "…" + contenido[len(contenido) - n // 2:]
        bajo, alto = (n, alto) if medir(corto) <= ancho else (bajo, n - 1)
    n = bajo
    return contenido[:n] + "…" if modo == "final" else contenido[:(n + 1) // 2] + "…" + contenido[len(contenido) - n // 2:]


class Recortable(tk.Label):
    """Etiqueta de una línea que nunca empuja a sus vecinas: lo que no cabe se acorta con «…»."""

    def __init__(self, padre, modo="final", **kw):
        self.completo, self.modo = kw.pop("text", ""), modo
        super().__init__(padre, width=1, text=self.completo, **kw)
        self.bind("<Configure>", lambda ev: self._ajustar(ev.width))

    def configure(self, cnf=None, **kw):
        if "text" in kw:
            self.completo = kw.pop("text")
            kw["text"] = self._corto(self.winfo_width())
        return super().configure(cnf, **kw)

    config = configure

    def _corto(self, ancho):
        return recortar(self.completo, self["font"], ancho - 2 * int(str(self["padx"])) - px(4), self.modo)

    def _ajustar(self, ancho):
        super().configure(text=self._corto(ancho))


def ajustar_texto(e, margen=0):
    e.bind("<Configure>", lambda ev: e.configure(wraplength=max(1, ev.width - margen)), add="+")


class Boton(tk.Label):
    """Botón plano. Se basa en Label porque tk.Button no dibuja borde ni foco visibles en Windows."""

    def __init__(self, padre, contenido, orden, primario=False, puntos=CUERPO, **kw):
        kw = {"padx": px(20), "pady": px(8)} | kw
        super().__init__(padre, text=contenido, font=fuente(puntos), highlightthickness=px(1), takefocus=1,
                         disabledforeground=DESACTIVADO, **kw)
        self.relleno = int(str(self["padx"])), int(str(self["pady"]))
        self.orden, self.primario, self.encima, self.presionado, self.foco = orden, primario, False, False, False
        self.bind("<Enter>", lambda _: self._pasar(True))
        self.bind("<Leave>", lambda _: self._pasar(False))
        self.bind("<FocusIn>", lambda _: self._enfocar(True))
        self.bind("<FocusOut>", lambda _: self._enfocar(False))
        self.bind("<ButtonPress-1>", lambda _: self._presionar(True))
        self.bind("<ButtonRelease-1>", lambda _: self._soltar())
        self.bind("<Return>", lambda _: self.invoke())
        self.bind("<space>", lambda _: self.invoke())
        self._colorear()

    def invoke(self):
        if self["state"] == "normal":
            self.orden()

    def _pasar(self, encima):
        self.encima = encima
        self._colorear()

    def _enfocar(self, foco):
        """El foco es un anillo y el paso del ratón, un tono: se distinguen aunque coincidan en pantalla."""
        self.foco = foco
        anillo = px(1) if not foco else px(4) if alto_contraste else px(2)
        extra = anillo - px(1)  # el anillo crece hacia dentro, para que nada se mueva
        self.configure(highlightthickness=anillo, padx=self.relleno[0] - extra, pady=self.relleno[1] - extra)
        self._colorear()

    def _presionar(self, si):
        """El tono cambia al presionar, no al soltar: confirma de inmediato que el clic llegó."""
        self.presionado = si
        self._colorear()

    def _soltar(self):
        dentro = self.presionado and self.encima
        self._presionar(False)
        if dentro:
            self.invoke()

    def resaltar(self, primario):
        self.primario = primario
        self._colorear()

    def habilitar(self, si):
        self.configure(state="normal" if si else "disabled", takefocus=int(si))
        self._colorear()

    def _colorear(self):
        activo = self["state"] == "normal"
        if not activo:
            fondo = TONOS["neutro"][0]
            borde = DESACTIVADO if alto_contraste else fondo
        elif self.primario:
            fondo = AZUL_PRESIONADO if self.presionado else AZUL_OSCURO if self.encima else AZUL
            borde = TINTA if self.foco else fondo
        else:
            fondo = PRESIONADO if self.presionado else LATERAL_ACTIVO if self.encima else PANEL
            borde = TINTA if self.foco else LINEA
        color = SOBRE_AZUL if self.primario else TINTA
        if alto_contraste and activo and self.foco:  # un anillo de TINTA apenas se distingue de AZUL en esos temas
            fondo, color, borde = BLANCO, TINTA, AZUL if self.primario else TINTA
        self.configure(bg=fondo, fg=color, highlightbackground=borde, highlightcolor=borde, cursor="hand2" if activo else "arrow")


def _desplazables(widget):
    """Contenedores desplazables que rodean a `widget`, del más cercano al más lejano."""
    while isinstance(widget, tk.Misc):
        if isinstance(widget, Desplazable):
            yield widget
        widget = widget.master


def _seguir_foco(ev):
    for d in _desplazables(ev.widget):
        d.ver(ev.widget)


def _rueda(ev):
    if not isinstance(ev.widget, tk.Misc):  # lista abierta de un Combobox
        return
    w = ev.widget.winfo_containing(ev.x_root, ev.y_root)
    if w is not None and w.winfo_class() in ("Text", "Treeview") and w.yview() != (0, 1):  # ya se recorren solos
        return
    d = next((d for d in _desplazables(w) if d.sobra()), None)
    if d:
        d.lienzo.yview_scroll(-1 if ev.delta > 0 else 1, "units")


def poner_barra(w, al_cambiar=None):
    """Barra vertical a la derecha de `w`, que ya está empacado; solo aparece cuando hace falta."""
    barra, antes = ttk.Scrollbar(w.master, command=w.yview), False

    def mover(desde, hasta):
        nonlocal antes
        barra.set(desde, hasta)
        sobra = float(desde) > 0 or float(hasta) < 1
        if sobra == antes:  # configurar `w` lo redibuja y vuelve a llamar aquí: sin esto no terminaría
            return
        antes = sobra
        if sobra:
            barra.pack(side="right", fill="y", before=w)
        else:
            barra.pack_forget()
        if al_cambiar:
            al_cambiar(sobra)

    w.configure(yscrollcommand=mover)
    return barra


def recorrer_con_teclado(w):
    """Flechas, páginas, Inicio y Fin para un texto que no se edita."""
    def mover(orden, *args):
        orden(*args)
        return "break"  # sin las teclas propias del widget

    for tecla, n, que in (("Up", -1, "units"), ("Down", 1, "units"), ("Prior", -1, "pages"), ("Next", 1, "pages")):
        w.bind(f"<{tecla}>", lambda _, n=n, que=que: mover(w.yview_scroll, n, que))
    w.bind("<Home>", lambda _: mover(w.yview_moveto, 0))
    w.bind("<End>", lambda _: mover(w.yview_moveto, 1))


class Desplazable(tk.Frame):
    """Contenedor con barra vertical que solo aparece cuando hace falta.

    Con `alto_min`, el contenido llena el alto disponible y solo se desplaza si hay menos que ese mínimo.
    Con `lectura`, pide el alto de su contenido y, si no cabe, se recorre también con el teclado: es para
    textos, que no tienen controles a los que llevar el foco.
    """

    def __init__(self, padre, alto_min=None, lectura=False):
        super().__init__(padre, bg=padre["bg"])
        self.alto_min, self.lectura = alto_min, lectura
        self.lienzo = tk.Canvas(self, bg=self["bg"], highlightthickness=0, width=1, height=1)
        self.barra = ttk.Scrollbar(self, command=self.lienzo.yview)
        self.lienzo.configure(yscrollcommand=self.barra.set)
        self.lienzo.pack(side="left", fill="both", expand=True)
        self.contenido = tk.Frame(self.lienzo, bg=self["bg"])
        self._ventana = self.lienzo.create_window(0, 0, anchor="nw", window=self.contenido)
        if lectura:
            self.configure(highlightthickness=px(1), highlightbackground=self["bg"])
            self.lienzo.bind("<FocusIn>", lambda _: self.configure(highlightbackground=TINTA))
            self.lienzo.bind("<FocusOut>", lambda _: self.configure(highlightbackground=self["bg"]))
            recorrer_con_teclado(self.lienzo)
        self.contenido.bind("<Configure>", self._medir)
        self.lienzo.bind("<Configure>", self._medir)

    def _alto(self):
        return self.contenido.winfo_reqheight() if self.alto_min is None else max(self.alto_min, self.lienzo.winfo_height())

    def sobra(self):
        return self._alto() > self.lienzo.winfo_height()

    def ver(self, widget):
        """Desplaza lo mínimo para que `widget` quede a la vista."""
        self.update_idletasks()
        if not self.sobra():
            return
        arriba = widget.winfo_rooty() - self.contenido.winfo_rooty()
        abajo, vista = arriba + widget.winfo_height(), self.lienzo.winfo_height()
        desde = self.lienzo.canvasy(0)
        if arriba < desde or widget.winfo_height() > vista:
            self.lienzo.yview_moveto(arriba / self._alto())
        elif abajo > desde + vista:
            self.lienzo.yview_moveto((abajo - vista) / self._alto())

    def _medir(self, _=None):
        alto = self._alto()
        self.lienzo.itemconfigure(self._ventana, width=self.lienzo.winfo_width(),
                                  height=alto if self.alto_min else 0)  # 0: el que pida el contenido
        self.lienzo.configure(scrollregion=(0, 0, 1, alto))
        if self.lectura:
            self.lienzo.configure(height=alto, takefocus=int(self.sobra()))
        if self.sobra() and not self.barra.winfo_manager():
            self.barra.pack(side="right", fill="y", before=self.lienzo, padx=(px(10) if self.alto_min else 0, 0))
        elif not self.sobra() and self.barra.winfo_manager():
            self.barra.pack_forget()


def encabezado(padre, titulo, subtitulo=None):
    """Título de la vista y distintivo a la derecha. Devuelve (título, subtítulo, distintivo)."""
    fila = marco(padre)
    fila.pack(fill="x", pady=(px(14), 0))
    distintivo = etiqueta(fila)
    distintivo.pack(side="right", anchor="n", pady=px(8))
    t = Recortable(fila, text=titulo, font=fuente(TITULO, True), fg=TINTA, bg=fila["bg"], anchor="w")
    t.pack(fill="x")
    s = texto(fila, subtitulo or "", LISTA, color=GRIS)
    if subtitulo is not None:
        s.pack(anchor="w")
    return t, s, distintivo
