import json
import math
import tkinter as tk
from statistics import median
from tkinter import ttk

from . import tema as T
from .canal import RAIZ
from .vista_partida import miles, milisegundos, o_raya

# Casos y criterios de la sección de evaluación del reporte.
NUMERICAS = {"Tiempo", "Nodos", "Profundidad"}
BANCOS = json.loads((RAIZ / "datos" / "bancos.json").read_text(encoding="utf-8"))


class VistaEvaluacion(tk.Frame):
    def __init__(self, padre, app):
        super().__init__(padre, bg=T.BLANCO)
        self.titulo, _, self.distintivo = T.encabezado(self, "Preparar evaluación")
        pestanas = T.marco(self)
        pestanas.pack(fill="x", pady=(T.px(14), T.px(8)))
        self.b_preparar = T.Boton(pestanas, "Preparar pruebas", lambda: self.mostrar("preparar"))
        self.b_resultados = T.Boton(pestanas, "Resultados", lambda: self.mostrar("resultados"))
        self.b_preparar.pack(side="left")
        self.b_resultados.pack(side="left", padx=T.px(8))
        T.linea(self).pack(fill="x")
        self.preparar, self.resultados = T.marco(self), T.marco(self)
        self.preparada = self.ejemplo = False
        self._construir_preparar()
        self.mostrar("preparar")

    def mostrar(self, cual):
        prep = cual == "preparar"
        (self.resultados if prep else self.preparar).pack_forget()
        (self.preparar if prep else self.resultados).pack(fill="both", expand=True)
        self.b_preparar.resaltar(prep)
        self.b_resultados.resaltar(not prep)
        self.titulo.configure(text="Preparar evaluación" if prep else "Resultados de evaluación")
        if prep:
            self._estado_preparacion()
        else:
            self._construir_resultados()

    def _estado_preparacion(self):
        T.pintar(self.distintivo, "Sin ejecutar", "neutro")
        self.estado.configure(text="Preparado; falta conectar el evaluador" if self.preparada else "Aún no preparado")
        self.carga.configure(text=carga_prevista(self._caso(), int(self.repeticiones.get()),
                                                 int(self.presupuesto.get().split()[0])))

    def _caso(self):
        return BANCOS[self.juego.get()][self.tipo.get()]

    # ---- preparación

    def _construir_preparar(self):
        pie = T.marco(self.preparar)
        pie.pack(side="bottom", fill="x")
        T.linea(pie).pack(fill="x", pady=(0, T.px(16)))
        T.Boton(pie, "Preparar ejecución", lambda: self._marcar(True), primario=True).pack(side="left")
        T.Boton(pie, "Ver resultados de ejemplo", self._ver_ejemplo).pack(side="left", padx=T.px(12))
        cuerpo = T.marco(self.preparar)
        cuerpo.pack(fill="both", expand=True, pady=T.px(16))
        for c in (0, 2):
            cuerpo.columnconfigure(c, weight=1, uniform="c")
        cuerpo.rowconfigure(0, weight=1)
        izq, der = T.marco(cuerpo), T.marco(cuerpo)
        izq.grid(row=0, column=0, sticky="nsew")
        T.linea(cuerpo, vertical=True).grid(row=0, column=1, sticky="ns", padx=T.px(24))
        der.grid(row=0, column=2, sticky="nsew")
        T.texto(izq, "Banco de casos", T.SECCION, True).pack(anchor="w")
        self.juego = self._lista(izq, "Juego", list(BANCOS), self._cambiar_juego)
        self.tipo = self._lista(izq, "Tipo de comprobación", [], self._cambiar_tipo)
        self.banco = self._fijo(izq, "Banco")
        self.casos = self._fijo(izq, "Casos distintos")
        self.repeticiones = self._lista(izq, "Ejecuciones por caso", ["1", "3", "5", "10"],
                                        lambda: self._marcar(False))
        T.texto(der, "Condiciones de ejecución", T.SECCION, True).pack(anchor="w")
        self.presupuesto = self._lista(der, "Presupuesto por decisión", ["1000 ms", "500 ms", "2000 ms"],
                                       lambda: self._marcar(False))
        self.carga = self._fijo(der, "Carga prevista")
        self.estado = self._fijo(der, "Estado de ejecución")
        T.linea(der).pack(fill="x", pady=T.px(8))
        T.texto(der, "Criterio de comparación", T.APARTADO, True).pack(anchor="w")
        self.criterio = T.texto(der, color=T.GRIS)
        self.criterio.pack(fill="x", pady=T.px(4))
        T.ajustar_texto(self.criterio)
        a = T.aviso(der)
        T.pintar(a, "Las respuestas de referencia pertenecen al evaluador.", "info")
        a.pack(fill="x", pady=(T.px(4), 0))
        pie.lift()  # Tab sigue el orden de la pantalla: primero las listas y luego los botones
        self._cambiar_juego()

    def _lista(self, padre, nombre, valores, orden):
        T.texto(padre, nombre, color=T.GRIS).pack(anchor="w", pady=(T.px(12), T.px(4)))
        c = ttk.Combobox(padre, values=valores, state="readonly", font=T.fuente(T.CUERPO))
        c.pack(fill="x")
        if valores:
            c.set(valores[0])
        c.bind("<<ComboboxSelected>>", lambda _: orden())
        return c

    def _fijo(self, padre, nombre):
        T.texto(padre, nombre, color=T.GRIS).pack(anchor="w", pady=(T.px(12), T.px(4)))
        e = tk.Label(padre, font=T.fuente(T.CUERPO), fg=T.TINTA, bg=T.PANEL, anchor="w", padx=T.px(10), pady=T.px(8),
                     highlightthickness=1, highlightbackground=T.LINEA)
        e.pack(fill="x")
        return e

    def _cambiar_juego(self):
        tipos = list(BANCOS[self.juego.get()])
        self.tipo.configure(values=tipos)
        self.tipo.set(tipos[0])
        self._cambiar_tipo()

    def _cambiar_tipo(self):
        c = self._caso()
        self.banco.configure(text=c["banco"])
        self.casos.configure(text=c["descripcion"])
        self.criterio.configure(text="\n".join(c["criterio"]))
        # Comprobar reglas no pide decisiones al agente.
        self.presupuesto.configure(state="disabled" if c["unidad"] == "comprobaciones" else "readonly")
        self._marcar(False)

    def _marcar(self, preparada):
        self.preparada = preparada
        self._estado_preparacion()

    def _ver_ejemplo(self):
        self.ejemplo = True
        self.mostrar("resultados")

    # ---- resultados

    def _construir_resultados(self):
        r = self.resultados
        for w in r.winfo_children():
            w.destroy()
        if not self.ejemplo:
            T.pintar(self.distintivo, "Sin resultados", "neutro")
            T.texto(r, "Todavía no hay ejecuciones registradas.", T.DESTACADO).pack(anchor="w", pady=T.px(24))
            T.Boton(r, "Ver resultados de ejemplo", self._ver_ejemplo).pack(anchor="w")
            return
        T.pintar(self.distintivo, "Ejemplo", "neutro")
        casos = json.loads((RAIZ / "datos" / "resultados_ejemplo.json").read_text(encoding="utf-8"))["casos"]
        m = resumir(casos)
        pie = T.marco(r)
        pie.pack(side="bottom", fill="x")
        T.linea(pie).pack(fill="x", pady=T.px(10))
        T.Boton(pie, "Volver a preparar", lambda: self.mostrar("preparar"), primario=True).pack(side="left")
        a = T.aviso(r)
        T.pintar(a, "Los resultados de ejemplo no corresponden a una ejecución real.", "info")
        a.pack(side="bottom", fill="x", pady=(T.px(8), 0))

        T.texto(r, "Resumen ilustrativo", T.SECCION, True).pack(anchor="w", pady=(T.px(8), T.px(4)))
        fila = T.marco(r)
        fila.pack(fill="x")
        indicadores = (("Acierto", f"{m['aciertos']} / {m['ejecuciones']} · {m['acierto']:.0f} %", None),
                       ("Tiempo por decisión", f"Mediana: {milisegundos(m['mediana'])}",
                        f"Percentil 95: {milisegundos(m['p95'])}"),
                       ("Nodos expandidos", miles(m["nodos"]),
                        "Profundidad máx.: " + o_raya(m["profundidad"], miles)),
                       ("Posiciones distintas", m["posiciones"], None), ("Ejecuciones", m["ejecuciones"], None))
        for i, (nombre, valor, extra) in enumerate(indicadores):
            fila.columnconfigure(2 * i, weight=1)
            if i:
                T.linea(fila, vertical=True).grid(row=0, column=2 * i - 1, sticky="ns", padx=(0, T.px(16)))
            f = T.marco(fila)
            f.grid(row=0, column=2 * i, sticky="nw")
            T.texto(f, nombre, color=T.GRIS).pack(anchor="w")
            T.texto(f, valor, T.APARTADO, True).pack(anchor="w", pady=T.px(2))
            if extra:
                T.texto(f, extra, color=T.GRIS).pack(anchor="w")
            if not i:
                barra = tk.Frame(f, bg=T.LINEA, width=T.px(150), height=T.px(8))
                barra.pack(anchor="w")
                tk.Frame(barra, bg=T.AZUL).place(relwidth=m["acierto"] / 100, relheight=1)
        T.linea(r).pack(fill="x", pady=T.px(8))

        T.texto(r, "Detalle por caso", T.SECCION, True).pack(anchor="w", pady=(0, T.px(6)))
        columnas = {"Caso": 75, "Resultado esperado": 145, "Resultado obtenido": 145, "Tiempo": 85, "Nodos": 75,
                    "Profundidad": 105, "Terminación": 130}
        caja = T.marco(r)
        caja.pack(fill="x")
        tabla = ttk.Treeview(caja, columns=list(columnas), show="headings", height=len(casos), selectmode="browse")
        for c, ancho in columnas.items():
            lado = "e" if c in NUMERICAS else "w"  # cifras a la derecha, para compararlas de un vistazo
            tabla.heading(c, text=c, anchor=lado)
            tabla.column(c, anchor=lado, width=T.px(ancho), stretch=True)
        tabla.tag_configure("par", background=T.PANEL)
        tabla.tag_configure("agotado", foreground=T.TONOS["error"][1])
        for i, c in enumerate(casos):
            marcas = [e for e, si in (("par", i % 2), ("agotado", c["obtenido"] is None)) if si]
            tabla.insert("", "end", tags=marcas, values=(
                c["caso"], " / ".join(c["esperado"]), c["obtenido"] or "—", milisegundos(c["tiempo_ms"]),
                miles(c["nodos"]), o_raya(c.get("profundidad"), miles), c["terminacion"]))
        tabla.pack(side="left", fill="both", expand=True)
        T.poner_barra(tabla)
        tabla.focus(tabla.get_children()[0])  # sin una fila de partida, las flechas no hacen nada
        pie.lift()


def resumir(casos):
    """Los tiempos agotados y las acciones no aceptadas permanecen en el denominador."""
    aciertos = sum(c["obtenido"] in c["esperado"] for c in casos)
    tiempos = sorted(c["tiempo_ms"] for c in casos)
    profundidades = [c["profundidad"] for c in casos if c.get("profundidad") is not None]
    return {"aciertos": aciertos, "ejecuciones": len(casos), "acierto": 100 * aciertos / len(casos),
            "mediana": median(tiempos),
            "p95": tiempos[math.ceil(.95 * len(tiempos)) - 1],  # rango más cercano: siempre es un tiempo medido
            "profundidad": max(profundidades, default=None), "nodos": sum(c["nodos"] for c in casos),
            "posiciones": len({c["caso"] for c in casos})}


def carga_prevista(caso, repeticiones, presupuesto_ms):
    total = caso["casos"] * repeticiones
    texto = f"{miles(total)} {caso['unidad']}"
    if caso["unidad"] != "decisiones":
        return texto
    s = math.ceil(total * presupuesto_ms / 1000)
    h, m, s = s // 3600, s % 3600 // 60, s % 60
    partes = [f"{v} {u}" for v, u in ((h, "h"), (m, "min"), (s, "s")) if v]
    return f"{texto}, hasta {' '.join(partes)}"
