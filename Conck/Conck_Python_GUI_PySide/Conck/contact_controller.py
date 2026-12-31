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
        """添加或修改联系人的表单对话框：contact 为 None 时是添加，否则是修改。"""
        super().__init__(parent)
        """设置对话框大小"""
        self.setGeometry(get_fit_rect(800, 600, 2))
        """记录原联系人，修改模式下用来回填表单和保留 id"""
        self._contact: Contact | None = contact
        self.setWindowTitle("修改联系人" if contact else "添加联系人")

        """分别保存已添加的地址、电话号码、邮箱"""
        self.addresses: list[str] = []
        self.numbers: list[str] = []
        self.emails: list[str] = []

        """姓名部分输入框"""
        self.name_edit: QLineEdit = QLineEdit(self)
        self.name_edit.setPlaceholderText("请输入姓名……")

        """性别部分输入框与选择器"""
        self.gender_edit: QLineEdit = QLineEdit(self)
        self.gender_choicer: QComboBox = QComboBox(self)
        """输入框默认“男”且禁止手动编辑，实际取值由下拉框决定"""
        self.gender_edit.setText("男")
        self.gender_edit.setEnabled(False)
        self.gender_choicer.addItems(["男", "女"])
        """下拉框切换后，把新值同步到禁用的输入框"""
        self.gender_choicer.activated.connect(self._gender_choicer_activated)

        """地址部分输入框与添加按钮"""
        self.addresses_edit: QLineEdit = QLineEdit(self)
        self.addresses_edit.setPlaceholderText("请输入地址……")
        self.addresses_add_button: QPushButton = QPushButton("添加", self)
        """下方展示已添加地址的滚动区及其内部布局"""
        self.addresses_display_area, self.addresses_display_layout = self._make_display_area()
        """回车或点击“添加”都会把输入内容加入地址列表"""
        self.addresses_edit.returnPressed.connect(self._addresses_add)
        self.addresses_add_button.clicked.connect(self._addresses_add)

        """电话号码部分输入框与添加按钮"""
        self.numbers_edit: QLineEdit = QLineEdit(self)
        self.numbers_edit.setPlaceholderText("请输入电话号码……")
        self.numbers_add_button: QPushButton = QPushButton("添加", self)
        """下方展示已添加电话号码的滚动区及其内部布局"""
        self.numbers_display_area, self.numbers_display_layout = self._make_display_area()
        """回车或点击“添加”都会把输入内容加入电话号码列表"""
        self.numbers_edit.returnPressed.connect(self._numbers_add)
        self.numbers_add_button.clicked.connect(self._numbers_add)

        """邮箱部分输入框与添加按钮"""
        self.emails_edit: QLineEdit = QLineEdit(self)
        self.emails_edit.setPlaceholderText("请输入邮箱地址……")
        self.emails_add_button: QPushButton = QPushButton("添加", self)
        """下方展示已添加邮箱的滚动区及其内部布局"""
        self.emails_display_area, self.emails_display_layout = self._make_display_area()
        """回车或点击“添加”都会把输入内容加入邮箱列表"""
        self.emails_edit.returnPressed.connect(self._emails_add)
        self.emails_add_button.clicked.connect(self._emails_add)

        # --- 操作按钮 ---
        ensure_button: QPushButton = QPushButton("确定", self)
        cancel_button: QPushButton = QPushButton("取消", self)
        """“确定”校验并保存表单，“取消”直接关闭对话框"""
        ensure_button.clicked.connect(self._ensure)
        cancel_button.clicked.connect(self.reject)

        # --- 修改模式：把原联系人填进表单 ---
        if contact is not None:
            """回填姓名和性别"""
            self.name_edit.setText(contact.name)
            self.gender_edit.setText(contact.gender)
            self.gender_choicer.setCurrentText(contact.gender)
            """把原地址、电话号码、邮箱逐条加入对应列表和展示区"""
            for text in contact.addresses:
                self._add_item_text(self.addresses, self.addresses_display_layout, text)
            for text in contact.numbers:
                self._add_item_text(self.numbers, self.numbers_display_layout, text)
            for text in contact.emails:
                self._add_item_text(self.emails, self.emails_display_layout, text)

        # --- 组装 ---
        """从上到下依次摆放：姓名、性别、地址、电话号码、电子邮箱"""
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

        """底部放“确定”和“取消”两个操作按钮"""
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
        """内容控件跟随滚动区大小变化"""
        area.setWidgetResizable(True)
        """固定高度 80 像素"""
        area.setFixedHeight(80)

        """滚动区里的容器，条目用纵向布局从上往下排"""
        container: QWidget = QWidget()
        layout: QVBoxLayout = QVBoxLayout(container)
        layout.setContentsMargins(2, 2, 2, 2)
        layout.setSpacing(2)
        layout.setAlignment(Qt.AlignmentFlag.AlignTop)

        """把容器放进滚动区"""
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

        """标题行：左侧留白、标题、右侧留白"""
        prompt_row: QHBoxLayout = QHBoxLayout()
        prompt_row.addStretch(1)
        prompt_row.addWidget(QLabel(prompt_text, self))
        prompt_row.addStretch(49)

        """控件行：把传入的输入框和按钮依次横向排开"""
        control_row: QHBoxLayout = QHBoxLayout()
        for control in controls:
            control_row.addWidget(control)

        """按顺序放入标题行和控件行，并在各行之间加弹簧分隔"""
        section.addStretch(1)
        section.addLayout(prompt_row)
        section.addStretch(1)
        section.addLayout(control_row)
        section.addStretch(1)

        """有展示区时放在控件行下方"""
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
        """去掉首尾空白，内容为空就不添加"""
        text: str = edit.text().strip()
        if not text:
            return
        self._add_item_text(values, area_layout, text)
        """添加后清空输入框，方便继续输入下一条"""
        edit.clear()

    def _add_item_text(
        self,
        values: list[str],
        area_layout: QVBoxLayout,
        text: str,
    ) -> None:
        """按给定文字加一个“文字 + ×”的条目（预填和手动添加都用它）。"""
        """条目容器，带细边框和圆角"""
        item: QWidget = QWidget()
        item.setStyleSheet(
            "QWidget { border: 1px solid #bbb; border-radius: 3px; }"
        )
        item_layout: QHBoxLayout = QHBoxLayout(item)
        item_layout.setContentsMargins(4, 0, 2, 0)
        item_layout.setSpacing(4)

        """左边显示文字，右边放删除按钮"""
        label: QLabel = QLabel(text)
        remove_button: QPushButton = QPushButton("×")
        remove_button.setFixedSize(20, 20)

        item_layout.addWidget(label)
        item_layout.addStretch(1)
        item_layout.addWidget(remove_button)

        """放进展示区和数据列表，再给删除按钮绑定动作"""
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
        """删除一个已添加的条目：从数据列表和布局中去掉，并销毁控件。"""
        if text in values:
            values.remove(text)
        area_layout.removeWidget(item)
        item.deleteLater()

    def _addresses_add(self):
        """地址输入框回车或点击“添加”时调用：把内容加入地址列表。"""
        self._append_item(self.addresses, self.addresses_edit, self.addresses_display_layout)

    def _numbers_add(self):
        """电话号码输入框回车或点击“添加”时调用：把内容加入电话号码列表。"""
        self._append_item(self.numbers, self.numbers_edit, self.numbers_display_layout)

    def _emails_add(self):
        """邮箱输入框回车或点击“添加”时调用：把内容加入邮箱列表。"""
        self._append_item(self.emails, self.emails_edit, self.emails_display_layout)

    # ---------- 其他 ----------

    def _gender_choicer_activated(self):
        """下拉框选中某一项后，把该文字写进性别输入框。"""
        self.gender_edit.setText(self.gender_choicer.currentText())

    def _ensure(self):
        """校验必填项并把表单保存到数据库；校验失败或保存失败时提示用户。"""
        name: str = self.name_edit.text().strip()
        gender: str = self.gender_edit.text().strip()
        """姓名、性别不能为空，并且至少需要一个电话号码"""
        will_save: bool = bool(name) and bool(gender) and len(self.numbers) > 0
        if not will_save:
            QMessageBox.warning(self, "提示", "联系人必须有姓名、性别和至少一个电话号码")
            return

        """构造 Contact；修改模式下带上原联系人的 id"""
        contact: Contact = Contact(
            name=name,
            gender=gender,
            addresses=list(self.addresses),
            numbers=list(self.numbers),
            emails=list(self.emails),
            id=self._contact.id if self._contact else None,
        )
        """添加模式调用 save，修改模式调用 update；保存失败弹出错误框"""
        try:
            if self._contact is None:
                save_contact(contact)
            else:
                update_contact(contact)
        except Exception as e:
            QMessageBox.critical(self, "错误", f"保存失败：{e}")
            return

        """保存成功后关闭对话框，返回 Accepted"""
        self.accept()
