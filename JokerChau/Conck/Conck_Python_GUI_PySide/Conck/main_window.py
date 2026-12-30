from PySide6.QtWidgets import (
    QMainWindow, QWidget,
    QVBoxLayout, QHBoxLayout,
    QLineEdit, QLabel, QPushButton,
    QDialog,QScrollArea,
    QMessageBox,QGridLayout,
)
from PySide6.QtCore import (
    Qt,
)
from repository import (
    load_contacts,delete_contact,
)
from util import (
    get_fit_rect
)
from contact_controller import ContactController
from contact import Contact
from contact_card import ContactCard

class MainWindow(QMainWindow):
    def __init__(self):
        super().__init__()
        self._init_main_window()

    def _init_main_window(self):
        """初始化窗口大小"""
        self.setGeometry(get_fit_rect(800, 600, 2))
        """初始化窗口中心控件"""
        self.central_widget: QWidget = QWidget()
        self.setCentralWidget(self.central_widget)

        main_layout: QVBoxLayout = QVBoxLayout(self.central_widget)
        self.top_layout: QVBoxLayout = QVBoxLayout()
        self.mid_layout: QVBoxLayout = QVBoxLayout()
        self.bottom_layout: QHBoxLayout = QHBoxLayout()
        main_layout.addLayout(self.top_layout, 2)
        main_layout.addLayout(self.mid_layout, 7)
        main_layout.addLayout(self.bottom_layout, 1)

        """顶部输入框与刷新按钮"""
        self._init_top_area()
        """中部展示区域：一行两个联系人卡片"""
        self._init_mid_area()
        """底部按钮区域"""
        self._init_bottom_area()
        self._refresh()  # 启动时先加载一次全部联系人

    def _init_top_area(self):
        search_prompt: QLabel = QLabel(self.central_widget)
        self._search_edit: QLineEdit = QLineEdit(self.central_widget)
        refresh_button: QPushButton = QPushButton(self.central_widget)
        h_layout_1: QHBoxLayout = QHBoxLayout()
        h_layout_2: QHBoxLayout = QHBoxLayout()

        h_layout_1.addStretch(58)
        h_layout_1.addWidget(search_prompt, 25)
        h_layout_1.addStretch(135)
        h_layout_2.addStretch(24)
        h_layout_2.addWidget(self._search_edit, 40)
        h_layout_2.addWidget(refresh_button, 8)
        h_layout_2.addStretch(24)
        self.top_layout.addStretch(1)
        self.top_layout.addLayout(h_layout_1)
        self.top_layout.addLayout(h_layout_2)
        self.top_layout.addStretch(1)

        search_prompt.setText(self.tr("搜索："))
        self._search_edit.setPlaceholderText("请输入联系人信息……")
        refresh_button.setText("刷新")

        self._search_edit.editingFinished.connect(self._search_by_input)
        refresh_button.clicked.connect(self._refresh_all)

    def _init_mid_area(self):
        self._contacts: list[Contact] = []
        self._selected_contact: Contact | None = None
        self._cards: dict[int, "ContactCard"] = {}

        self.contacts_area: QScrollArea = QScrollArea(self.central_widget)
        self.contacts_container: QWidget = QWidget()
        self.contacts_grid: QGridLayout = QGridLayout(self.contacts_container)

        # 设置展示区的卡片应跟随变化，且从左上角开始积累
        self.contacts_area.setWidgetResizable(True) # 让contacts_container跟随变化
        self.contacts_grid.setAlignment(Qt.AlignmentFlag.AlignTop | Qt.AlignmentFlag.AlignLeft)
        self.contacts_grid.setSpacing(6)
        self.contacts_area.setWidget(self.contacts_container)
        self.mid_layout.addWidget(self.contacts_area)

    def _init_bottom_area(self):
        add_button: QPushButton = QPushButton(self.central_widget)
        self._delete_button: QPushButton = QPushButton(self.central_widget)
        self._update_button: QPushButton = QPushButton(self.central_widget)

        self.bottom_layout.addStretch(1)
        self.bottom_layout.addWidget(add_button)
        self.bottom_layout.addStretch(1)
        self.bottom_layout.addWidget(self._delete_button)
        self.bottom_layout.addStretch(1)
        self.bottom_layout.addWidget(self._update_button)
        self.bottom_layout.addStretch(1)

        add_button.setText("添加")
        self._delete_button.setText("删除")
        self._delete_button.setEnabled(False)
        self._update_button.setText("修改")
        self._update_button.setEnabled(False)

        add_button.clicked.connect(self._add)
        self._delete_button.clicked.connect(self._delete)
        self._update_button.clicked.connect(self._update)

    def _search_by_input(self):
        """失焦或回车：按输入框内容模糊匹配；空输入等于刷新。"""
        self._refresh(self._search_edit.text().strip() or None)

    """!!!"""
    def _refresh(self, keyword: str | None = None):
        """重新从存储加载联系人并重建卡片；keyword 为空表示不过滤。"""
        self._contacts = load_contacts(keyword)
        self._selected_contact = None
        self._cards.clear()
        self._update_action_buttons()

        while self.contacts_grid.count():
            item = self.contacts_grid.takeAt(0)
            widget = item.widget()
            if widget is not None:
                widget.deleteLater()

        for index, contact in enumerate(self._contacts):
            card: ContactCard = ContactCard(contact)
            card.clicked.connect(self._select_contact)
            self.contacts_grid.addWidget(card, index // 2, index % 2)
            self._cards[id(contact)] = card

    def _update_action_buttons(self):
        """当选中联系人时将删除和修改按钮的状态更新为可用"""
        has_selection: bool = self._selected_contact is not None
        self._delete_button.setEnabled(has_selection)
        self._update_button.setEnabled(has_selection)

        """根据是否选中联系人为删除和修改按钮替换鼠标指针"""
        cursor = (
            Qt.CursorShape.PointingHandCursor if has_selection
            else Qt.CursorShape.ForbiddenCursor
        )
        self._delete_button.setCursor(cursor)
        self._update_button.setCursor(cursor)

    def _refresh_all(self):
        """刷新按钮：清空搜索框并重新显示全部联系人。"""
        self._search_edit.clear()
        self._refresh()

    """!!!"""
    def _select_contact(self, contact: Contact):
        """选中一个联系人：同一时间只有一个被选中。"""
        self._selected_contact = contact
        for card in self._cards.values():
            card.set_selected(card.contact is contact)
        self._update_action_buttons()

    def _add(self):
        add_window: ContactController = ContactController(self)
        if add_window.exec() == QDialog.DialogCode.Accepted:
            self._refresh()

    def _delete(self):
        if self._selected_contact is None or self._selected_contact.id is None:
            QMessageBox.information(self, "提示", "请先选择一个联系人")
            return
        delete_contact(self._selected_contact.id)
        self._refresh()

    def _update(self):
        if self._selected_contact is None or self._selected_contact.id is None:
            QMessageBox.information(self, "提示", "请先选择一个联系人")
            return

        update_window: ContactController = ContactController(self, self._selected_contact)
        if update_window.exec() == QDialog.DialogCode.Accepted:
            self._refresh()
