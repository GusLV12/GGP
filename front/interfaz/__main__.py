import ctypes
import sys

from .app import App

if sys.platform == "win32":
    ctypes.windll.shcore.SetProcessDpiAwareness(1)  # texto nítido con escala de pantalla
App().mainloop()
