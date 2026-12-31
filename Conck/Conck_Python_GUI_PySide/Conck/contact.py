from dataclasses import dataclass, field

@dataclass
class Contact:
    """一个联系人。id 为 None 表示还没保存到数据库。"""
    name: str
    gender: str = ""
    addresses: list[str] = field(default_factory=list)
    numbers: list[str] = field(default_factory=list)
    emails: list[str] = field(default_factory=list)
    id: int | None = None

    """每个元素是其中一个属性"""
    def display_lines(self) -> list[str]:
        """按 姓名 → 性别 → 地址 → 电话 → 邮箱 的顺序返回要显示的行，空的跳过。"""
        lines: list[str] = [f"姓名：{self.name}"]
        if self.gender:
            lines.append(f"性别：{self.gender}")
        if self.addresses:
            lines.append("地址：" + " / ".join(self.addresses))
        if self.numbers:
            lines.append("电话：" + " / ".join(self.numbers))
        if self.emails:
            lines.append("邮箱：" + " / ".join(self.emails))
        return lines