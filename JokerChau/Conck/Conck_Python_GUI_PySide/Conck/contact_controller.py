from PySide6.QtWidgets import (
    QDialog, QWidget, QLineEdit, QPushButton,
    QVBoxLayout, QHBoxLayout, QComboBox, QScrollArea,
    QLabel, QMessageBox,
)
from PySide6.QtCore import (
    Qt,
)
from contact import Contact
from util import get_fit_rect
from repository import (
    save_contact, update_contact,
)

class ContactController(QDialog):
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