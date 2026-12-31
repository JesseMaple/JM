from PySide6.QtWidgets import QVBoxLayout, QLabel, QFrame, QWidget
from PySide6.QtCore import Signal, Qt
from contact import Contact

class ContactCard(QFrame):
    """中间区域的一张联系人卡片：可点击选中。"""

    clicked = Signal(object)  # 点击卡片时发出，参数是这张卡片的 Contact

    def __init__(self, contact: Contact, parent: QWidget | None = None):
        super().__init__(parent)
        """保存联系人数据，点击卡片时把它传给外部"""
        self.contact: Contact = contact
        """设置对象名，供样式表只作用于这张卡片"""
        self.setObjectName("contactCard")
        """鼠标移到卡片上时显示手型指针"""
        self.setCursor(Qt.CursorShape.PointingHandCursor)
        """卡片最小宽度为 240 像素"""
        self.setMinimumWidth(240)

        """卡片内部用纵向布局排列联系人信息，四周留出内边距"""
        layout: QVBoxLayout = QVBoxLayout(self)
        layout.setContentsMargins(8, 6, 8, 6)
        layout.setSpacing(2)

        """把每一行文字创建一个标签，允许自动换行后加入布局"""
        for line in contact.display_lines():
            label: QLabel = QLabel(line, self)
            label.setWordWrap(True)
            layout.addWidget(label)

        """默认未选中"""
        self.set_selected(False)

    def set_selected(self, selected: bool) -> None:
        """根据是否选中，切换卡片的边框颜色和背景颜色。"""
        """未选中是灰框白底，选中是蓝框浅蓝底"""
        border_color: str = "#2d7ff9" if selected else "#bbbbbb"
        background: str = "#e8f1ff" if selected else "#ffffff"
        self.setStyleSheet(
            f"#contactCard {{ border: 2px solid {border_color}; "
            f"border-radius: 4px; background: {background}; }}"
        )

    def mousePressEvent(self, event):
        """点击卡片时发出 clicked 信号，把对应联系人传给外部。"""
        self.clicked.emit(self.contact)
        super().mousePressEvent(event)
