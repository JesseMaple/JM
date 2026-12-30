from PySide6.QtWidgets import QVBoxLayout, QLabel, QFrame, QWidget
from PySide6.QtCore import Signal, Qt
from contact import Contact

class ContactCard(QFrame):
    """中间区域的一张联系人卡片：可点击选中。"""

    clicked = Signal(object)

    def __init__(self, contact: Contact, parent: QWidget | None = None):
        super().__init__(parent)
        self.contact: Contact = contact
        self.setObjectName("contactCard")
        self.setCursor(Qt.CursorShape.PointingHandCursor)
        self.setMinimumWidth(240)

        layout: QVBoxLayout = QVBoxLayout(self)
        layout.setContentsMargins(8, 6, 8, 6)
        layout.setSpacing(2)

        for line in contact.display_lines():
            label: QLabel = QLabel(line, self)
            label.setWordWrap(True)
            layout.addWidget(label)

        self.set_selected(False)

    def set_selected(self, selected: bool) -> None:
        border_color: str = "#2d7ff9" if selected else "#bbbbbb"
        background: str = "#e8f1ff" if selected else "#ffffff"
        self.setStyleSheet(
            f"#contactCard {{ border: 2px solid {border_color}; "
            f"border-radius: 4px; background: {background}; }}"
        )

    def mousePressEvent(self, event):
        self.clicked.emit(self.contact)
        super().mousePressEvent(event)