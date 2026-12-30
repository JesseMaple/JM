from PySide6.QtCore import QRect
from PySide6.QtGui import QGuiApplication

def get_fit_rect(x: int, y: int, divisor: int) -> QRect:
    rect: QRect = QGuiApplication.primaryScreen().availableGeometry()
    useful_width: int = min(rect.width(), max(rect.width() // divisor, x))
    useful_height: int = min(rect.height(), max(rect.height() // divisor, y))
    useful_x: int = rect.width() // 2 - useful_width // 2
    useful_y: int = rect.height() // 2 - useful_height // 2
    return QRect(useful_x, useful_y, useful_width, useful_height)