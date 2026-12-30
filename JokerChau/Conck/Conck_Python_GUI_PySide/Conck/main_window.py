from PySide6.QtWidgets import (
    QMainWindow, QWidget,
    QVBoxLayout, QHBoxLayout,
    QLineEdit, QLabel, QPushButton,
    QDialog, QComboBox, QScrollArea,
    QMessageBox, QFrame, QGridLayout,
)
from PySide6.QtCore import (
    QRect, Qt, Signal,
)
from PySide6.QtGui import (
    QGuiApplication,
)
from repository import (
    Contact, load_contacts, save_contact, update_contact, delete_contact,
)
from util import (
    get_fit_rect
)

"""
创建实例
进行布局
设置属性
修饰视觉效果
布置信号与槽
"""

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

        self._search_edit.editingFinished.connect(self._search_input)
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

    # TODO: 以下函数均仍为更新
    def _init_bottom_area(self):
        add_button: QPushButton = QPushButton(self.central_widget)
        delete_button: QPushButton = QPushButton(self.central_widget)
        update_button: QPushButton = QPushButton(self.central_widget)
        self._delete_button = delete_button
        self._update_button = update_button
        add_button.setText("添加")
        delete_button.setText("删除")
        update_button.setText("修改")
        delete_button.setEnabled(False)
        update_button.setEnabled(False)
        self.bottom_layout.addStretch(1)
        self.bottom_layout.addWidget(add_button)
        self.bottom_layout.addStretch(1)
        self.bottom_layout.addWidget(delete_button)
        self.bottom_layout.addStretch(1)
        self.bottom_layout.addWidget(update_button)
        self.bottom_layout.addStretch(1)
        add_button.clicked.connect(self._add)
        delete_button.clicked.connect(self._delete)
        update_button.clicked.connect(self._update)

    def _search_input(self):
        """失焦或回车：按输入框内容模糊匹配；空输入等于刷新。"""
        keyword: str = self._search_edit.text().strip()
        self._refresh(keyword or None)

    def _refresh_all(self):
        """刷新按钮：清空搜索框并重新显示全部联系人。"""
        self._search_edit.clear()
        self._refresh()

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

    def _select_contact(self, contact: Contact):
        """选中一个联系人：同一时间只有一个被选中。"""
        self._selected_contact = contact
        for card in self._cards.values():
            card.set_selected(card.contact is contact)
        self._update_action_buttons()

    def _update_action_buttons(self):
        has_selection: bool = self._selected_contact is not None
        self._delete_button.setEnabled(has_selection)
        self._update_button.setEnabled(has_selection)

        cursor = (
            Qt.CursorShape.PointingHandCursor if has_selection
            else Qt.CursorShape.ForbiddenCursor
        )
        self._delete_button.setCursor(cursor)
        self._update_button.setCursor(cursor)

    def _add(self):
        add_window: AddWindow = AddWindow(self)
        if add_window.exec() == QDialog.DialogCode.Accepted:
            self._refresh()

    def _delete(self):
        if self._selected_contact is None or self._selected_contact.id is None:
            QMessageBox.information(self, "提示", "请先选择一个联系人")
            return
        delete_contact(self._selected_contact.id)
        self._refresh()

    def _update(self):
        if self._selected_contact is None:
            QMessageBox.information(self, "提示", "请先选择一个联系人")
            return

        update_window: AddWindow = AddWindow(self, self._selected_contact)
        if update_window.exec() == QDialog.DialogCode.Accepted:
            self._refresh()


class AddWindow(QDialog):
    def __init__(self, parent: QWidget, contact: Contact | None = None):
        super().__init__(parent)
        self.setGeometry(get_fit_rect(800, 600, 2))
        self._contact: Contact | None = contact
        self.setWindowTitle("修改联系人" if contact else "添加联系人")

        self.addresses: list[str] = []
        self.numbers: list[str] = []
        self.emails: list[str] = []

        # --- 姓名 ---
        self.name_edit: QLineEdit = QLineEdit(self)
        self.name_edit.setPlaceholderText("请输入姓名……")

        # --- 性别 ---
        self.gender_edit: QLineEdit = QLineEdit(self)
        self.gender_edit.setText("男")
        self.gender_edit.setEnabled(False)
        self.gender_choicer: QComboBox = QComboBox(self)
        self.gender_choicer.addItems(["男", "女"])
        self.gender_choicer.activated.connect(self._gender_choicer_activated)

        # --- 地址 ---
        self.addresses_edit: QLineEdit = QLineEdit(self)
        self.addresses_edit.setPlaceholderText("请输入地址……")
        self.addresses_add_button: QPushButton = QPushButton("添加", self)
        self.addresses_display_area, self.addresses_display_layout = self._make_display_area()
        self.addresses_edit.returnPressed.connect(self._addresses_add)
        self.addresses_add_button.clicked.connect(self._addresses_add)

        # --- 电话号码 ---
        self.numbers_edit: QLineEdit = QLineEdit(self)
        self.numbers_edit.setPlaceholderText("请输入电话号码……")
        self.numbers_add_button: QPushButton = QPushButton("添加", self)
        self.numbers_display_area, self.numbers_display_layout = self._make_display_area()
        self.numbers_edit.returnPressed.connect(self._numbers_add)
        self.numbers_add_button.clicked.connect(self._numbers_add)

        # --- 电子邮箱 ---
        self.emails_edit: QLineEdit = QLineEdit(self)
        self.emails_edit.setPlaceholderText("请输入邮箱地址……")
        self.emails_add_button: QPushButton = QPushButton("添加", self)
        self.emails_display_area, self.emails_display_layout = self._make_display_area()
        self.emails_edit.returnPressed.connect(self._emails_add)
        self.emails_add_button.clicked.connect(self._emails_add)

        # --- 操作按钮 ---
        ensure_button: QPushButton = QPushButton("确定", self)
        cancel_button: QPushButton = QPushButton("取消", self)
        ensure_button.clicked.connect(self._ensure)
        cancel_button.clicked.connect(self.reject)

        # --- 修改模式：把原联系人填进表单 ---
        if contact is not None:
            self.name_edit.setText(contact.name)
            self.gender_edit.setText(contact.gender)
            self.gender_choicer.setCurrentText(contact.gender)
            for text in contact.addresses:
                self._add_item_text(self.addresses, self.addresses_display_layout, text)
            for text in contact.numbers:
                self._add_item_text(self.numbers, self.numbers_display_layout, text)
            for text in contact.emails:
                self._add_item_text(self.emails, self.emails_display_layout, text)

        # --- 组装 ---
        main_layout: QVBoxLayout = QVBoxLayout(self)
        main_layout.addStretch(1)
        main_layout.addLayout(self._make_section("姓名：", [self.name_edit]))
        main_layout.addStretch(1)
        main_layout.addLayout(
            self._make_section("性别：", [self.gender_edit, self.gender_choicer])
        )
        main_layout.addStretch(1)
        main_layout.addLayout(
            self._make_section(
                "地址：",
                [self.addresses_edit, self.addresses_add_button],
                self.addresses_display_area,
            )
        )
        main_layout.addStretch(1)
        main_layout.addLayout(
            self._make_section(
                "电话号码：",
                [self.numbers_edit, self.numbers_add_button],
                self.numbers_display_area,
            )
        )
        main_layout.addStretch(1)
        main_layout.addLayout(
            self._make_section(
                "电子邮箱：",
                [self.emails_edit, self.emails_add_button],
                self.emails_display_area,
            )
        )
        main_layout.addStretch(1)

        operation_layout: QHBoxLayout = QHBoxLayout()
        operation_layout.addStretch(1)
        operation_layout.addWidget(ensure_button)
        operation_layout.addStretch(1)
        operation_layout.addWidget(cancel_button)
        operation_layout.addStretch(1)
        main_layout.addLayout(operation_layout)
        main_layout.addStretch(1)

    # ---------- 布局辅助 ----------

    def _make_display_area(self) -> tuple[QScrollArea, QVBoxLayout]:
        """滚动区：内部容器里的条目从上往下排。"""
        area: QScrollArea = QScrollArea(self)
        area.setWidgetResizable(True)
        area.setFixedHeight(80)

        container: QWidget = QWidget()
        layout: QVBoxLayout = QVBoxLayout(container)
        layout.setContentsMargins(2, 2, 2, 2)
        layout.setSpacing(2)
        layout.setAlignment(Qt.AlignmentFlag.AlignTop)

        area.setWidget(container)
        return area, layout

    def _make_section(
        self,
        prompt_text: str,
        controls: list[QWidget],
        display_area: QScrollArea | None = None,
    ) -> QVBoxLayout:
        """一个带标题的区块：标题行 + 控件行 + 可选的展示区。"""
        section: QVBoxLayout = QVBoxLayout()

        prompt_row: QHBoxLayout = QHBoxLayout()
        prompt_row.addStretch(1)
        prompt_row.addWidget(QLabel(prompt_text, self))
        prompt_row.addStretch(49)

        control_row: QHBoxLayout = QHBoxLayout()
        for control in controls:
            control_row.addWidget(control)

        section.addStretch(1)
        section.addLayout(prompt_row)
        section.addStretch(1)
        section.addLayout(control_row)
        section.addStretch(1)

        if display_area is not None:
            section.addWidget(display_area)
            section.addStretch(1)

        return section

    # ---------- 条目增删 ----------

    def _append_item(
        self,
        values: list[str],
        edit: QLineEdit,
        area_layout: QVBoxLayout,
    ) -> None:
        """把输入框内容加成一个“文字 + ×”的条目。"""
        text: str = edit.text().strip()
        if not text:
            return
        self._add_item_text(values, area_layout, text)
        edit.clear()

    def _add_item_text(
        self,
        values: list[str],
        area_layout: QVBoxLayout,
        text: str,
    ) -> None:
        """按给定文字加一个“文字 + ×”的条目（预填和手动添加都用它）。"""
        item: QWidget = QWidget()
        item.setStyleSheet(
            "QWidget { border: 1px solid #bbb; border-radius: 3px; }"
        )
        item_layout: QHBoxLayout = QHBoxLayout(item)
        item_layout.setContentsMargins(4, 0, 2, 0)
        item_layout.setSpacing(4)

        label: QLabel = QLabel(text)
        remove_button: QPushButton = QPushButton("×")
        remove_button.setFixedSize(20, 20)

        item_layout.addWidget(label)
        item_layout.addStretch(1)
        item_layout.addWidget(remove_button)

        area_layout.addWidget(item)
        values.append(text)

        remove_button.clicked.connect(
            lambda: self._remove_item(item, values, text, area_layout)
        )

    def _remove_item(
        self,
        item: QWidget,
        values: list[str],
        text: str,
        area_layout: QVBoxLayout,
    ) -> None:
        if text in values:
            values.remove(text)
        area_layout.removeWidget(item)
        item.deleteLater()

    def _addresses_add(self):
        self._append_item(self.addresses, self.addresses_edit, self.addresses_display_layout)

    def _numbers_add(self):
        self._append_item(self.numbers, self.numbers_edit, self.numbers_display_layout)

    def _emails_add(self):
        self._append_item(self.emails, self.emails_edit, self.emails_display_layout)

    # ---------- 其他 ----------

    def _gender_choicer_activated(self):
        self.gender_edit.setText(self.gender_choicer.currentText())

    def _ensure(self):
        name: str = self.name_edit.text().strip()
        gender: str = self.gender_edit.text().strip()
        will_save: bool = bool(name) and bool(gender) and len(self.numbers) > 0
        if not will_save:
            QMessageBox.warning(self, "提示", "联系人必须有姓名、性别和至少一个电话号码")
            return

        contact: Contact = Contact(
            name=name,
            gender=gender,
            addresses=list(self.addresses),
            numbers=list(self.numbers),
            emails=list(self.emails),
            id=self._contact.id if self._contact else None,
        )
        try:
            if self._contact is None:
                save_contact(contact)
            else:
                update_contact(contact)
        except Exception as e:
            QMessageBox.critical(self, "错误", f"保存失败：{e}")
            return

        self.accept()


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