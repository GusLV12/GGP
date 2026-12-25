import math
import tkinter as tk
from tkinter import font as tkfont
from tkinter import ttk

from . import tema as T
from .tablero import Hechos, Tablero
from .visual import partes

ESTADOS = {"curso": ("En curso", "exito"), "pausa": ("En pausa", "aviso"),
           "terminada": ("Terminada", "neutro"), "error": ("Interrumpida", "error")}
PAUSA_ENTRE_TURNOS = 450  # ms, para que se alcance a ver cada jugada
MARGEN = 1000  # ms que se conceden sobre el presupuesto antes de dar por perdido al núcleo


class VistaConfigurar(tk.Frame):
    def __init__(self, padre, app):
        super().__init__(padre, bg=T.BLANCO)
        self.app = app
        _, self.subtitulo, distintivo = T.encabezado(self, "Configurar partida", "")
        distintivo.pack_forget()
        self.vacio = T.marco(self)
        T.texto(self.vacio, "Primero valida una descripción de reglas.", T.DESTACADO).pack(anchor="w", pady=T.px(16))
        T.Boton(self.vacio, "Ir a Reglas", lambda: app.ir("reglas"), primario=True).pack(anchor="w")
        self.forma = T.marco(self)
        self.anterior = T.marco(self.forma)
        self.t_anterior = T.aviso(self.anterior)
        self.t_anterior.pack(fill="x", pady=(0, T.px(10)))
        T.Boton(self.anterior, "Volver a la partida", lambda: app.ir("partida")).pack(anchor="w")
        self.t_participantes = T.texto(self.forma, "Participantes", T.SECCION, True)
        self.t_participantes.pack(anchor="w", pady=(T.px(30), T.px(6)))
        self.participantes = T.marco(self.forma)
        self.participantes.pack(anchor="w")
        T.texto(self.forma, "Presupuesto por decisión (ms)", color=T.GRIS).pack(anchor="w", pady=(T.px(18), T.px(6)))
        self.presupuesto = tk.StringVar(value="1000")
        ttk.Combobox(self.forma, textvariable=self.presupuesto, font=T.fuente(T.CUERPO), width=20,
                     values=("500", "1000", "2000", "5000")).pack(anchor="w")
        self.error = T.texto(self.forma, color=T.ROJO)
        self.error.pack(anchor="w", pady=T.px(6))
        fila = T.marco(self.forma)
        fila.pack(anchor="w", pady=T.px(16))
        T.Boton(fila, "Iniciar partida", self.iniciar, primario=True).pack(side="left")
        T.Boton(fila, "Revisar reglas", lambda: app.ir("reglas")).pack(side="left", padx=T.px(12))
        self.cambiar_juego()

    def cambiar_juego(self):
        juego = self.app.juego
        (self.vacio if juego else self.forma).pack_forget()
        (self.forma if juego else self.vacio).pack(fill="both", expand=True)
        self.subtitulo.configure(text=juego.visual.nombre if juego else "Sin juego cargado")
        for w in self.participantes.winfo_children():
            w.destroy()
        self.controla = {}
        for i, rol in enumerate(juego.roles if juego else ()):
            T.texto(self.participantes, juego.visual.rol(rol), color=T.GRIS).grid(
                row=0, column=i, sticky="w", pady=T.px(6))
            v = self.controla[rol] = tk.StringVar(value="Agente")
            ttk.Combobox(self.participantes, textvariable=v, values=("Agente", "Humano"), state="readonly",
                         font=T.fuente(T.CUERPO), width=20).grid(row=1, column=i, padx=(0, T.px(20)))

    def actualizar(self):
        """Ofrece volver a la partida abierta, que se conserva hasta iniciar otra."""
        self.anterior.pack_forget()
        if self.app.en_partida:
            pausada = self.app.vistas["partida"].sin_terminar()
            T.pintar(self.t_anterior, "Tu partida está en pausa. Si inicias otra, se descarta." if pausada else
                     "Tu última partida sigue abierta. Si inicias otra, se descarta.", "aviso" if pausada else "info")
            self.anterior.pack(fill="x", pady=(T.px(20), 0), before=self.t_participantes)

    def iniciar(self):
        try:
            ms = int(self.presupuesto.get())
            if not 1 <= ms <= 600_000:
                raise ValueError
        except ValueError:
            self.error.configure(text="Escribe un número entero de milisegundos, entre 1 y 600000.")
            return
        self.error.configure(text="")
        self.app.iniciar_partida({r: v.get() == "Humano" for r, v in self.controla.items()}, ms)


class VistaPartida(tk.Frame):
    def __init__(self, padre, app):
        super().__init__(padre, bg=T.BLANCO)
        self.app = app
        self.generacion = 0  # descarta respuestas de una partida anterior
        self.modo, self.ocupado, self.espera = None, False, None
        self.devolver_foco = False

        der = T.marco(self, width=T.px(330))
        der.pack(side="right", fill="y")
        der.pack_propagate(False)
        T.linea(self, vertical=True).pack(side="right", fill="y", padx=T.px(20))
        izq = T.marco(self)
        izq.pack(side="left", fill="both", expand=True)

        self.titulo, self.subtitulo, self.distintivo = T.encabezado(izq, "Partida", "")
        self.fichas = T.marco(izq)
        self.fichas.pack(pady=(T.px(8), 0))
        self.turno = T.Recortable(izq, font=T.fuente(T.ESTADO, True), fg=T.TINTA, bg=izq["bg"], anchor="center")
        self.turno.pack(fill="x", pady=T.px(6))

        # De abajo hacia arriba, para que el tablero absorba el espacio restante.
        caja = T.marco(izq)
        caja.pack(side="bottom", fill="x", pady=(T.px(6), T.px(4)))
        self.historial = tk.Text(caja, height=3, width=1, font=T.fuente(T.CUERPO), fg=T.TINTA, bg=T.PANEL, relief="flat",
                                 bd=0, highlightthickness=T.px(1), highlightbackground=T.LINEA, highlightcolor=T.TINTA,
                                 padx=T.px(16), pady=T.px(6), spacing1=T.px(2), spacing3=T.px(2), state="disabled",
                                 cursor="arrow", wrap="word", takefocus=0)
        self.historial.pack(side="left", fill="both", expand=True)
        T.poner_barra(self.historial, lambda sobra: self.historial.configure(takefocus=int(sobra)))
        T.recorrer_con_teclado(self.historial)
        T.texto(izq, "Historial", T.APARTADO, True).pack(side="bottom", anchor="w")
        T.linea(izq).pack(side="bottom", fill="x", pady=(T.px(10), T.px(6)))
        controles = T.marco(izq)
        controles.pack(side="bottom")
        self.b_continuar = T.Boton(controles, "Continuar", self.alternar, primario=True, width=12)
        self.b_avanzar = T.Boton(controles, "Avanzar turno", self._decidir)
        self.b_configurar = T.Boton(controles, "Configurar partida", app.mostrar_configuracion)
        for b in (self.b_continuar, self.b_avanzar, self.b_configurar):
            b.pack(side="left", padx=T.px(6))
        self.tablero = Tablero(izq, self.jugar)
        self.hechos = Hechos(izq)
        for w in (controles, caja, der):  # Tab sigue el orden de la pantalla: estado, botones, historial y acciones
            w.lift()

        self.t_legales = T.texto(der, puntos=T.SECCION, negrita=True)
        self.t_legales.pack(anchor="w", pady=(T.px(20), T.px(8)))
        decision = T.marco(der)
        decision.pack(side="bottom", fill="x", pady=(0, T.px(40)))
        T.linea(decision).pack(fill="x", pady=T.px(16))
        self.t_decision = T.texto(decision, puntos=T.SECCION, negrita=True)
        self.t_decision.pack(anchor="w", pady=(0, T.px(8)))
        self.decision = {}
        for n in ("Acción", "Tiempo", "Nodos expandidos", "Profundidad", "Terminación"):
            f = T.marco(decision)
            f.pack(fill="x", pady=T.px(2))
            T.texto(f, n + ":", color=T.GRIS, width=17).pack(side="left", anchor="n")
            self.decision[n] = T.texto(f)
            self.decision[n].pack(side="left", fill="x", expand=True)
            T.ajustar_texto(self.decision[n])
        self.mensaje = T.aviso(decision)
        self.lista = T.Desplazable(der)
        self.lista.pack(fill="both", expand=True)

    # ---- ciclo de la partida

    def iniciar(self, humanos, presupuesto):
        self.abandonar()
        self.humanos, self.presupuesto = humanos, presupuesto
        self.jugadas, self.situacion, self.ultima = [], None, None
        self.modo = "curso" if any(humanos.values()) else "pausa"
        n = sum(humanos.values())
        self.subtitulo.configure(text=("Agente contra agente", "Humano contra agente", "Humano contra humano")[n])
        self._rotular()
        self._decidido("Próxima decisión", "pendiente" if n < 2 else "sin agentes")
        self._pedir("iniciar")

    def _rotular(self):
        """Título y fichas; dependen del dibujo, que puede descartarse al recibir el primer estado."""
        visual, humanos = self.app.juego.visual, self.humanos
        self.titulo.configure(text=f"Partida de {visual.nombre}")
        for w in self.fichas.winfo_children():
            w.destroy()
        self.etiquetas = {}
        agentes = iter("AB")
        # Cada ficha cabe en su parte del ancho, con lugar para la utilidad final (« · 100»).
        ancho = self.fichas.master.winfo_width() if self.fichas.master.winfo_width() > 1 else T.px(440)
        cupo = ancho / len(self.app.juego.roles) - T.px(2 * 16 + 12 + 44)
        for rol in self.app.juego.roles:
            quien = "Humano" if humanos[rol] else "Agente" + ("" if any(humanos.values()) else f" {next(agentes)}")
            e = self.etiquetas[rol] = T.etiqueta(self.fichas)
            # Se acorta el rol, nunca quién lo controla, y en medio: dos roles suelen diferir al final.
            resto = f" · {quien}"
            e.nombre = T.recortar(visual.rol(rol), e["font"], cupo - tkfont.Font(font=e["font"]).measure(resto),
                                  "medio") + resto
            e.pack(side="left", padx=T.px(6))

    def abandonar(self):
        self.generacion += 1
        self.ocupado = False
        self._cancelar_espera()

    def alternar(self):
        self.modo = "pausa" if self.modo == "curso" else "curso"
        self._cancelar_espera()
        self._pintar()
        self._seguir()

    def pausar(self):
        if self.modo == "curso":
            self.alternar()

    def sin_terminar(self):
        return self.modo in ("curso", "pausa")

    def jugar(self, accion):
        if not self._puede_elegir():
            return
        grabada = self.app.canal.esperada
        if grabada and accion != grabada:
            self._avisar(f"Demostración: aquí solo está grabada la jugada {self.app.juego.visual.accion(grabada)}.",
                         "info")
            return
        self.mensaje.pack_forget()
        self._pedir("aplicar", accion=accion)

    def _puede_elegir(self):
        s = self.situacion
        return bool(s and self.modo == "curso" and not self.ocupado and self.humanos[s["turno"]])

    def _decidir(self):
        self.espera = None
        if not self.ocupado:
            self._decidido("Próxima decisión", "calculando…")
            self._pedir("decidir", limite_ms=self.presupuesto + MARGEN, presupuesto_ms=self.presupuesto)

    def _pedir(self, op, **datos):
        generacion, self.ocupado = self.generacion, True
        rol = self.situacion["turno"] if self.situacion else None

        def listo(r):
            if generacion != self.generacion:
                return
            previa = self.situacion
            problema = revisar(self.app.juego.roles, r, previa["legales"] if op == "decidir" else None)
            if problema:
                fallo(f"Violación detectada: {problema}.")
                return
            self.ocupado, self.situacion = False, r
            visual = self.app.juego.visual
            if not visual.corresponde(r["estado"], r["legales"]):
                visual.sin_dibujo()
                self._rotular()
            accion = datos.get("accion") or r.get("accion")
            if accion:
                self.jugadas.append((rol, accion))
                self.ultima = accion
            if op == "decidir":
                self._decidido("Última decisión", self.app.juego.visual.accion(accion), r)
                if (r["tiempo_ms"] or 0) > self.presupuesto:
                    self._avisar(f"La decisión superó el presupuesto de {miles(self.presupuesto)} ms.", "aviso")
            if r["terminal"]:
                self.modo = "terminada"
            self._pintar()
            self._seguir()

        def fallo(mensaje):
            if generacion != self.generacion:
                return
            self.ocupado, self.modo = False, "error"
            self._decidido("Próxima decisión", "sin decisión")
            self._avisar(mensaje, "error")
            self._pintar()

        self._pintar()
        self.app.canal.solicitar(op, listo, fallo, **datos)

    def _seguir(self):
        s = self.situacion
        if s and self.modo == "curso" and not self.ocupado and not self.humanos[s["turno"]]:
            self._cancelar_espera()
            self.espera = self.after(PAUSA_ENTRE_TURNOS, self._decidir)

    def _cancelar_espera(self):
        if self.espera:
            self.after_cancel(self.espera)
            self.espera = None

    # ---- presentación

    def _avisar(self, mensaje, tono):
        T.pintar(self.mensaje, mensaje, tono)
        self.mensaje.pack(fill="x", pady=T.px(10))

    def _decidido(self, titulo, accion, r=None):
        self.mensaje.pack_forget()
        self.t_decision.configure(text=titulo)
        r = r or {}
        valores = (accion, o_raya(r.get("tiempo_ms"), milisegundos), o_raya(r.get("nodos"), miles),
                   o_raya(r.get("profundidad"), miles), o_raya(r.get("terminacion")))
        for e, v in zip(self.decision.values(), valores):
            e.configure(text=v)

    def _pintar(self):
        visual, s = self.app.juego.visual, self.situacion
        T.pintar(self.distintivo, *ESTADOS[self.modo])
        activo = s["turno"] if s else None
        for rol, e in self.etiquetas.items():
            utilidad = f" · {s['utilidades'][rol]}" if s and s["terminal"] else ""
            e.configure(text=e.nombre + utilidad, bg=T.AZUL if rol == activo else T.PANEL, fg=T.SOBRE_AZUL if rol == activo else T.TINTA)
        if s:
            self.turno.configure(text="Partida interrumpida" if self.modo == "error" else self._resultado()
                                 if s["terminal"] else f"Turno de {visual.rol(activo)}")
            elegible = self._puede_elegir()
            self._mostrar_estado(s["estado"], s["legales"] if elegible else ())
            self._listar(s["legales"], elegible)
        else:
            self.turno.configure(text=" ")
            self._mostrar_estado([], ())
            self._listar([], False)
        detenida = self.modo in ("terminada", "error") or s is None
        self.b_continuar.configure(text="Pausar" if self.modo == "curso" else "Continuar")
        self.b_continuar.habilitar(not detenida)
        self.b_avanzar.habilitar(not detenida and self.modo == "pausa" and not self.ocupado
                                 and not self.humanos[activo])
        h = self.historial
        h.configure(state="normal")
        h.delete("1.0", "end")
        h.insert("end", "\n".join(f"{i}.   {visual.rol(r)}  →  {visual.accion(a)}"
                                  for i, (r, a) in enumerate(self.jugadas, 1)) or "Sin movimientos")
        h.configure(state="disabled")
        h.see("end")

    def _mostrar_estado(self, estado, legales):
        visual = self.app.juego.visual
        con, sin = (self.tablero, self.hechos) if visual.tablero else (self.hechos, self.tablero)
        if not con.winfo_manager():
            sin.pack_forget()
            con.pack(fill="both", expand=True, pady=(0, T.px(8)))
        self.tablero.mostrar(visual, estado, legales, self.ultima)
        if not visual.tablero:
            self.hechos.mostrar(estado, visual.sin_tablero)

    def _resultado(self):
        visual, u = self.app.juego.visual, self.situacion["utilidades"]
        mejor = max(u.values())
        ganan = [visual.rol(r) for r, v in u.items() if v == mejor]
        return f"Victoria de {ganan[0]}" if len(ganan) == 1 else "Empate"

    def _con_foco(self):
        """El control con foco en esta ventana, aunque otra aplicación esté al frente."""
        try:
            return self.focus_lastfor()
        except KeyError:  # lista abierta de un Combobox: tkinter no la conoce
            return "otro"

    def _listar(self, legales, elegible):
        visual, caja = self.app.juego.visual, self.lista.contenido
        self.t_legales.configure(text=f"Acciones legales · {len(legales)}")
        # La lista se rehace en cada turno. Si se jugó con el teclado, el foco vuelve a ella cuando toque elegir.
        self.devolver_foco |= getattr(self._con_foco(), "master", None) is caja
        for w in caja.winfo_children():
            w.destroy()
        textos = [visual.accion(a) for a in legales]
        ancho = max(map(tkfont.Font(font=T.fuente(T.CUERPO)).measure, textos), default=0) + T.px(22)
        disponible = self.lista.winfo_width() - T.px(18) if self.lista.winfo_width() > 1 else T.px(300)
        # Cuatro columnas solo si caben sin cortar; si una acción no cabe ni sola, se parte en líneas.
        columnas = next((c for c in (4, 2) if len(legales) > 9 and c * ancho <= disponible), 1)
        for c in range(4):
            caja.columnconfigure(c, weight=1 if c < columnas else 0, uniform="a" if c < columnas else "")
        for i, a in enumerate(legales):
            if elegible:
                w = T.Boton(caja, visual.accion(a), lambda a=a: self.jugar(a), padx=T.px(8), pady=T.px(4), anchor="w")
            else:
                w = tk.Label(caja, text=visual.accion(a), font=T.fuente(T.CUERPO), fg=T.TINTA, anchor="w",
                             bg=T.BLANCO if (i // columnas) % 2 else T.PANEL, padx=T.px(9), pady=T.px(7))
            if columnas == 1:
                w.configure(wraplength=disponible - T.px(20), justify="left")
            w.grid(row=i // columnas, column=i % columnas, sticky="ew")
        if not legales:
            # Un marco sin hijos conserva su última altura: se fuerza a encoger.
            caja.configure(height=1)
        if self.devolver_foco and self.winfo_ismapped() and (elegible or self.modo in ("terminada", "error")):
            self.devolver_foco = False
            if self._con_foco() in (None, self.winfo_toplevel()):  # no se quita de otro control
                (caja.winfo_children()[0] if elegible else self.b_configurar).focus_set()


def revisar(roles, s, elegibles=None):
    """Describe el primer incumplimiento visible en una respuesta del núcleo, o devuelve None.

    Cubre lo que se puede ver por el canal: RA-11 para el rol en turno y RA-12.
    """
    if not isinstance(s, dict):
        return "la respuesta no trae una situación"
    faltan = [c for c in ("estado", "turno", "legales", "terminal", "utilidades") if c not in s]
    if elegibles is not None:
        faltan += [c for c in ("accion", "tiempo_ms", "nodos") if c not in s]
    if faltan:
        return "la respuesta no incluye " + ", ".join(faltan)
    formas = {"estado": terminos, "legales": terminos, "terminal": lambda v: type(v) is bool,
              "turno": lambda v: v is None or isinstance(v, str),
              "utilidades": lambda v: v is None or isinstance(v, dict)}
    if elegibles is not None:
        formas |= {"accion": lambda v: isinstance(v, str), "tiempo_ms": medida, "nodos": medida,
                   "profundidad": medida, "terminacion": lambda v: v is None or isinstance(v, str)}
    for campo, bien in formas.items():
        if not bien(s.get(campo)):
            return f"«{campo}» no tiene la forma acordada"
    if elegibles is not None and s["accion"] not in elegibles:
        return f"el agente eligió una acción ilegal, {s['accion']}"
    if s["terminal"]:
        for rol in roles:
            u = (s["utilidades"] or {}).get(rol)
            if type(u) is not int or not 0 <= u <= 100:
                return f"el estado final no da a «{rol}» una utilidad única entre 0 y 100"
    elif s["turno"] not in roles:
        return "el estado no indica un rol en turno"
    elif not s["legales"]:
        return f"«{s['turno']}» no tiene acciones legales y la partida no ha terminado"
    return None


def terminos(v):
    return isinstance(v, list) and all(isinstance(t, str) and partes(t) for t in v)


def medida(v):
    return v is None or type(v) in (int, float) and 0 <= v < math.inf


def o_raya(valor, formato=str):
    return "—" if valor is None else formato(valor)


def miles(n):
    return f"{n:,}".replace(",", " ")


def milisegundos(t):
    return "menos de 1 ms" if t < 1 else f"{miles(round(t))} ms"
