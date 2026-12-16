import sqlite3
from dataclasses import dataclass, field
from pathlib import Path

DB_PATH = Path(__file__).parent / "conck.db"

_SCHEMA = """
CREATE TABLE IF NOT EXISTS contacts (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    name       TEXT NOT NULL,
    gender     TEXT NOT NULL DEFAULT '',
    created_at TEXT NOT NULL DEFAULT (datetime('now', 'localtime'))
);

CREATE TABLE IF NOT EXISTS addresses (
    contact_id INTEGER NOT NULL REFERENCES contacts(id) ON DELETE CASCADE,
    position   INTEGER NOT NULL,
    value      TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_addresses_contact ON addresses(contact_id);

CREATE TABLE IF NOT EXISTS phones (
    contact_id INTEGER NOT NULL REFERENCES contacts(id) ON DELETE CASCADE,
    position   INTEGER NOT NULL,
    value      TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_phones_contact ON phones(contact_id);

CREATE TABLE IF NOT EXISTS emails (
    contact_id INTEGER NOT NULL REFERENCES contacts(id) ON DELETE CASCADE,
    position   INTEGER NOT NULL,
    value      TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_emails_contact ON emails(contact_id);
"""

# 子表名 -> Contact 上的属性名
_CHILD_TABLES: tuple[tuple[str, str], ...] = (
    ("addresses", "addresses"),
    ("phones", "numbers"),
    ("emails", "emails"),
)


@dataclass
class Contact:
    """一个联系人。id 为 None 表示还没保存到数据库。"""

    name: str
    gender: str = ""
    addresses: list[str] = field(default_factory=list)
    numbers: list[str] = field(default_factory=list)
    emails: list[str] = field(default_factory=list)
    id: int | None = None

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


def _connect() -> sqlite3.Connection:
    conn = sqlite3.connect(DB_PATH)
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA foreign_keys = ON")
    conn.executescript(_SCHEMA)
    return conn


def _insert_values(conn: sqlite3.Connection, contact_id: int,
                   table: str, values: list[str]) -> None:
    conn.executemany(
        f"INSERT INTO {table}(contact_id, position, value) VALUES (?, ?, ?)",
        [(contact_id, position, value) for position, value in enumerate(values)],
    )


def load_contacts(keyword: str | None = None) -> list[Contact]:
    """读出联系人；给 keyword 时按姓名、性别、地址、电话、邮箱做模糊匹配。"""
    like = f"%{keyword}%" if keyword else None

    with _connect() as conn:
        if like is None:
            rows = conn.execute(
                "SELECT id, name, gender FROM contacts ORDER BY id"
            ).fetchall()
        else:
            rows = conn.execute(
                """
                SELECT DISTINCT c.id, c.name, c.gender
                FROM contacts c
                LEFT JOIN addresses a ON a.contact_id = c.id
                LEFT JOIN phones    p ON p.contact_id = c.id
                LEFT JOIN emails    e ON e.contact_id = c.id
                WHERE c.name   LIKE ?
                   OR c.gender LIKE ?
                   OR a.value  LIKE ?
                   OR p.value  LIKE ?
                   OR e.value  LIKE ?
                ORDER BY c.id
                """,
                (like, like, like, like, like),
            ).fetchall()

        contacts: dict[int, Contact] = {
            row["id"]: Contact(name=row["name"], gender=row["gender"], id=row["id"])
            for row in rows
        }

        for table, attr in _CHILD_TABLES:
            query = (
                f"SELECT contact_id, value FROM {table} "
                f"ORDER BY contact_id, position"
            )
            for row in conn.execute(query):
                contact = contacts.get(row["contact_id"])
                if contact is not None:
                    getattr(contact, attr).append(row["value"])

        return list(contacts.values())


def save_contact(contact: Contact) -> int:
    """新增联系人，返回数据库里的 id。"""
    with _connect() as conn:
        cursor = conn.execute(
            "INSERT INTO contacts(name, gender) VALUES (?, ?)",
            (contact.name, contact.gender),
        )
        contact_id = cursor.lastrowid
        for table, attr in _CHILD_TABLES:
            _insert_values(conn, contact_id, table, getattr(contact, attr))
        contact.id = contact_id
        return contact_id


def update_contact(contact: Contact) -> None:
    """按 id 更新联系人：先改主表，再把子表整体替换。"""
    if contact.id is None:
        raise ValueError("update_contact: contact.id 不能为 None")

    with _connect() as conn:
        conn.execute(
            "UPDATE contacts SET name = ?, gender = ? WHERE id = ?",
            (contact.name, contact.gender, contact.id),
        )
        for table, attr in _CHILD_TABLES:
            conn.execute(f"DELETE FROM {table} WHERE contact_id = ?", (contact.id,))
            _insert_values(conn, contact.id, table, getattr(contact, attr))


def delete_contact(contact_id: int) -> None:
    """删除联系人，子表数据靠外键级联一起删。"""
    with _connect() as conn:
        conn.execute("DELETE FROM contacts WHERE id = ?", (contact_id,))
