import tkinter as tk
from pathlib import Path
from tkinter import filedialog

from . import tema as T
from .canal import JUEGOS
from .visual import Visual

# Trazos del icono en una retícula de 0 a 1: palomita, cruz o guion.
ICONOS = {"correcta": ([[(.28, .52), (.44, .68), (.73, .36)]], "VERDE"),
          "error": ([[(.32, .32), (.68, .68)], [(.68, .32), (.32, .68)]], "ROJO"),
          "simulada": ([[(.3, .5), (.7, .5)]], "GRIS"), None: ([], "LINEA")}
NOMBRES = ("Roles", "Estado inicial", "Acciones y transición", "Terminalidad y utilidades")


class VistaReglas(tk.Frame):
    def __init__(self, padre, app):
        super().__init__(padre, bg=T.BLANCO)
        self.app, self.ruta = app, None
        self.generacion = 0  # descarta la respuesta de una validación anterior
        T.encabezado(self, "Reglas del juego", "Carga y revisa una descripción externa")[2].pack_forget()
        cuerpo = T.marco(self)
        cuerpo.pack(fill="both", expand=True, pady=(T.px(30), 0))
        cuerpo.columnconfigure(0, weight=3, uniform="c")
        cuerpo.columnconfigure(2, weight=2, uniform="c")
        cuerpo.rowconfigure(0, weight=1)
        izq, der = T.marco(cuerpo), T.marco(cuerpo)
        izq.grid(row=0, column=0, sticky="nsew")
        T.linea(cuerpo, vertical=True).grid(row=0, column=1, sticky="ns", padx=T.px(24))
        der.grid(row=0, column=2, sticky="nsew")

        T.texto(izq, "Archivo de reglas", T.SECCION, True).pack(anchor="w")
        tarjeta = self._tarjeta(izq)
        tarjeta.pack(fill="x", pady=(T.px(10), T.px(24)))
        self.archivo = T.Recortable(tarjeta, modo="medio", font=T.fuente(T.DESTACADO), fg=T.TINTA,
                                    bg=tarjeta["bg"], anchor="w")
        self.archivo.pack(fill="x")
        self.estado_archivo = T.texto(tarjeta, color=T.GRIS)
        self.estado_archivo.pack(anchor="w")

        # Los botones se reservan abajo primero, para que una vista previa larga no los esconda.
        fila = T.marco(izq)
        fila.pack(side="bottom", anchor="w", pady=T.px(20))  # alineado con «Configurar partida»
        self.b_archivo = T.Boton(fila, "Elegir archivo", self.elegir, primario=True)
        self.b_archivo.pack(side="left")
        self.b_validar = T.Boton(fila, "Validar descripción", self.revalidar)
        self.b_validar.pack(side="left", padx=T.px(12))
        T.texto(izq, "Vista previa semántica", T.SECCION, True).pack(anchor="w")
        caja = T.marco(izq)
        caja.pack(fill="both", expand=True, pady=(T.px(10), 0))
        caja.columnconfigure(0, weight=1)
        # Si falta alto, solo cede la tarjeta (se desplaza); si sobra, se lo queda la fila vacía.
        caja.rowconfigure(0, weight=1)
        caja.rowconfigure(2, weight=10_000)
        tarjeta = self._tarjeta(caja)
        tarjeta.grid(row=0, column=0, sticky="new")
        self.previa = T.Desplazable(tarjeta, lectura=True)
        self.previa.pack(fill="both", expand=True)
        T.texto(caja, "GDL con base e input", T.NOTA, color=T.GRIS).grid(row=1, column=0, sticky="w", pady=(T.px(6), 0))

        fila.lift()  # Tab sigue el orden de la pantalla: primero la vista previa y luego los botones

        T.texto(der, "Validación de descripción", T.SECCION, True).pack(anchor="w")
        self.veredicto = tk.Label(der, font=T.fuente(T.DESTACADO, True), anchor="w", padx=T.px(16), pady=T.px(14))
        self.veredicto.pack(fill="x", pady=(T.px(10), T.px(14)))
        self.filas = {}
        for n in NOMBRES:
            f = T.marco(der)
            f.pack(fill="x")
            icono = tk.Canvas(f, width=T.px(26), height=T.px(26), bg=T.BLANCO, highlightthickness=0)
            icono.pack(side="left", padx=(T.px(8), T.px(14)), pady=T.px(11))
            T.texto(f, n, T.LISTA).pack(side="left")
            self.filas[n] = icono
            T.linea(der).pack(fill="x")
        self.caja_detalle = T.Desplazable(der, lectura=True)
        self.detalle = T.aviso(self.caja_detalle.contenido)
        self.detalle.pack(fill="x")
        self.b_configurar = T.Boton(der, "Configurar partida", app.mostrar_configuracion, primario=True)
        self.b_configurar.pack(side="bottom", fill="x", pady=T.px(20))
        self._limpiar()

    @staticmethod
    def _tarjeta(padre):
        return tk.Frame(padre, bg=T.PANEL, highlightthickness=1, highlightbackground=T.LINEA,
                        padx=T.px(18), pady=T.px(12))

    # ---- acciones

    def revalidar(self):
        if self.app.confirmar_descarte():
            self.validar()

    def elegir(self):
        ruta = filedialog.askopenfilename(
            parent=self, title="Archivo de reglas", initialdir=JUEGOS,
            filetypes=[("Descripciones GDL", "*.gdl *.kif"), ("Todos los archivos", "*.*")])
        if ruta and self.app.confirmar_descarte():
            self.abrir(ruta)

    def abrir(self, ruta):
        self._limpiar()
        self.app.descartar_juego()
        self.ruta = Path(ruta)
        self.archivo.configure(text=self.ruta.name)
        if self._leer() is None:
            return
        self.b_archivo.configure(text="Cambiar archivo")
        self.b_archivo.resaltar(False)
        self.b_validar.primario = True
        self.b_validar.habilitar(True)
        T.pintar(self.veredicto, "Sin validar", "neutro")

    def _leer(self):
        try:
            contenido = self.ruta.read_text(encoding="utf-8-sig")
        except (OSError, UnicodeDecodeError) as e:
            T.pintar(self.veredicto, "No se pudo leer el archivo", "error")
            self.estado_archivo.configure(fg=T.ROJO, text="Ya no existe o no se puede abrir" if isinstance(e, OSError)
                                          else "No se pudo leer como texto UTF-8")
            return None
        self.estado_archivo.configure(text="Archivo cargado", fg=T.GRIS)
        return contenido

    def validar(self):
        # Lo ya validado deja de valer: el archivo pudo cambiar y validar de nuevo reinicia el núcleo.
        self.app.descartar_juego()
        self._sin_resultado("No disponible: la descripción no se ha podido validar.")
        contenido = self._leer()  # se relee: pudo corregirse en un editor
        if contenido is None:
            return
        self.b_validar.habilitar(False)
        T.pintar(self.veredicto, "Validando…", "neutro")
        generacion = self.generacion

        def listo(r):
            if generacion != self.generacion:
                return
            problema = revisar_carga(r)
            if problema:
                fallo(f"El núcleo envió una respuesta no válida: {problema}.")
            else:
                self._mostrar(r)

        def fallo(mensaje):
            if generacion != self.generacion:
                return
            T.pintar(self.veredicto, "No se pudo validar", "error")
            self._detallar(mensaje, "error")
            self.b_validar.habilitar(True)

        self.app.canal.solicitar("cargar", listo, fallo, texto=contenido)

    # ---- presentación

    def _limpiar(self):
        self.archivo.configure(text="Ningún archivo")
        self.estado_archivo.configure(text="Elige una descripción en GDL", fg=T.GRIS)
        T.pintar(self.veredicto, "Sin descripción", "neutro")
        self._sin_resultado("Valida la descripción para ver sus roles, estado inicial y acciones.")
        self.b_validar.habilitar(False)

    def _sin_resultado(self, previa):
        """Retira lo que dejó la validación anterior y deja de esperar su respuesta."""
        self.generacion += 1
        self._resumir([("", previa)])
        for n in NOMBRES:
            self._icono(n, None)
        self.caja_detalle.pack_forget()
        self.b_configurar.habilitar(False)

    def _mostrar(self, r):
        visual = Visual(self.ruta)
        self.b_validar.primario = False
        self.b_validar.habilitar(True)
        self.caja_detalle.pack_forget()
        for c in r["comprobaciones"]:
            self._icono(c["nombre"], c["estado"])
        if "resumen" in r:
            s = r["resumen"]
            pares = [("Juego", visual.nombre), ("Roles", ", ".join(map(visual.rol, r["roles"])) or "—")]
            if not r["provisional"]:
                pares += [("Estado inicial", contar(s["hechos_iniciales"], "hecho")),
                          ("Acciones", ", ".join(s["acciones"]) or "—"),
                          ("Fin", contar(s["reglas_terminal"], "regla") + " de terminal"),
                          ("Sentencias", s["sentencias"])]
            self._resumir(pares)
        else:
            self._resumir([("", "No disponible: corrige el archivo y vuelve a validarlo.")])
        if not r["aceptada"]:
            n = len(r["diagnosticos"])
            T.pintar(self.veredicto, f"Rechazada · {n} errores" if n > 1 else "Descripción rechazada", "error")
            self._detallar("\n".join(map(self._diagnostico, r["diagnosticos"])), "error")
            return
        falta = r.get("sin_comprobar")
        if falta:
            T.pintar(self.veredicto, "Sin errores en la revisión parcial", "aviso")
        else:
            T.pintar(self.veredicto, "Descripción aceptada", "exito")
        if r["provisional"]:
            T.pintar(self.veredicto, "Descripción provisional", "aviso")
            self._detallar("Este archivo todavía no contiene las reglas; la partida es una demostración.", "aviso")
        elif not r["jugable"]:
            self._detallar("El núcleo no puede jugar esta descripción.", "aviso")
        elif falta:
            self._detallar(f"Falta comprobar: {', '.join(falta)}. Puede contener errores no detectados.", "aviso")
        if r["jugable"]:
            self.b_configurar.habilitar(True)
            self.app.usar_juego(visual, r["roles"])

    @staticmethod
    def _diagnostico(d):
        lugar = f" (línea {d['linea']}, columna {d['columna']})" if d["linea"] else ""
        return f"{d['nivel']}{lugar}: {d['mensaje']}."

    def _detallar(self, mensaje, tono):
        T.pintar(self.detalle, mensaje, tono)
        self.caja_detalle.pack(fill="x", pady=T.px(14))
        self.caja_detalle.lienzo.yview_moveto(0)

    def _resumir(self, pares):
        for w in self.previa.contenido.winfo_children():
            w.destroy()
        self.previa.lienzo.yview_moveto(0)
        for nombre, valor in pares:
            f = T.marco(self.previa.contenido)
            f.pack(fill="x", pady=T.px(3))
            if nombre:
                T.texto(f, nombre + ":", T.LISTA, True).pack(side="left", anchor="n")
            v = T.texto(f, valor, T.LISTA, color=T.TINTA if nombre else T.GRIS)
            v.pack(side="left", fill="x", expand=True)
            T.ajustar_texto(v)

    def _icono(self, nombre, estado):
        c, (trazos, color) = self.filas[nombre], ICONOS[estado]
        m, color = T.px(26), getattr(T, color)  # al dibujar: el alto contraste cambia los colores del tema
        c.delete("all")
        c.create_oval(1, 1, m - 1, m - 1, fill=color if estado else T.BLANCO, outline=color)
        for trazo in trazos:
            c.create_line(*[v * m for punto in trazo for v in punto], fill=T.BLANCO, width=T.px(2.2),
                          capstyle="round", joinstyle="round")


def revisar_carga(r):
    """Describe lo primero que falta o no tiene la forma acordada al cargar reglas, o devuelve None."""
    def textos(v):
        return isinstance(v, list) and all(isinstance(x, str) for x in v)

    def numero(v):
        return type(v) is int and v >= 0

    def filas(v, bien):
        return isinstance(v, list) and all(isinstance(x, dict) and bien(x) for x in v)

    if not isinstance(r, dict):
        return "no trae los datos de la descripción"
    formas = {
        "aceptada": lambda v: type(v) is bool, "jugable": lambda v: type(v) is bool,
        "diagnosticos": lambda v: filas(v, lambda d: textos([d.get("nivel"), d.get("mensaje")]) and (
            d.get("linea") is None or numero(d["linea"]) and numero(d.get("columna")))),
        "comprobaciones": lambda v: filas(v, lambda c: c.get("nombre") in NOMBRES and textos([c.get("estado")])
                                          and c["estado"] in ICONOS)}
    if r.get("aceptada") is True or "resumen" in r:
        formas |= {"roles": textos, "provisional": lambda v: type(v) is bool}
    if "resumen" in r:
        formas["resumen"] = lambda s: isinstance(s, dict) and textos(s.get("acciones")) and all(
            numero(s.get(c)) for c in ("sentencias", "hechos_iniciales", "reglas_terminal"))
    if r.get("sin_comprobar") is not None:
        formas["sin_comprobar"] = textos
    for campo, bien in formas.items():
        if campo not in r:
            return f"falta «{campo}»"
        if not bien(r[campo]):
            return f"«{campo}» no tiene la forma acordada"
    if r["aceptada"] and r["jugable"] and not 1 <= len(r["roles"]) <= 2:
        return f"declara jugable un juego con {len(r['roles'])} roles"
    return None


def contar(n, nombre):
    return f"{n} {nombre}" + ("" if n == 1 else "s")
