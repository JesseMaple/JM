import sqlite3
from contact import Contact
from pathlib import Path

"""数据库文件与当前脚本放在同一目录"""
DB_PATH = Path(__file__).parent / "conck.db"

"""建表 SQL：联系人主表，以及地址、电话、邮箱三个子表"""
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

def _connect() -> sqlite3.Connection:
    """打开数据库连接：开启外键、确保表结构存在。"""
    conn = sqlite3.connect(DB_PATH)
    """查询结果按列名访问，可以直接用 row["id"]"""
    conn.row_factory = sqlite3.Row
    """SQLite 默认不检查外键，每次新连接都要打开"""
    conn.execute("PRAGMA foreign_keys = ON")
    """建表语句都带 IF NOT EXISTS，每次连接执行也没问题"""
    conn.executescript(_SCHEMA)
    return conn


def _insert_values(conn: sqlite3.Connection, contact_id: int,
                   table: str, values: list[str]) -> None:
    """把某个联系人的一组值按顺序写入指定子表，position 记录条目顺序。"""
    conn.executemany(
        f"INSERT INTO {table}(contact_id, position, value) VALUES (?, ?, ?)",
        [(contact_id, position, value) for position, value in enumerate(values)],
    )


def load_contacts(keyword: str | None = None) -> list[Contact]:
    """读出联系人；给 keyword 时按姓名、性别、地址、电话、邮箱做模糊匹配。"""
    """把 keyword 包成 LIKE 模式；为空时不过滤"""
    like = f"%{keyword}%" if keyword else None

    with _connect() as conn:
        """没有 keyword：直接查询所有联系人的主表信息"""
        if like is None:
            rows = conn.execute(
                "SELECT id, name, gender FROM contacts ORDER BY id"
            ).fetchall()
        else:
            """有 keyword：连上三张子表，任意字段匹配即可；DISTINCT 避免同一联系人出现多次"""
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

        """先按 id 建好联系人的主表信息，子表内容稍后再补"""
        contacts: dict[int, Contact] = {
            row["id"]: Contact(name=row["name"], gender=row["gender"], id=row["id"])
            for row in rows
        }

        """逐张子表读取：按 contact_id 找到联系人，按 position 的顺序追加到对应属性"""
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
        """先插入主表，拿到自增生成的 contact_id"""
        cursor = conn.execute(
            "INSERT INTO contacts(name, gender) VALUES (?, ?)",
            (contact.name, contact.gender),
        )
        contact_id = cursor.lastrowid
        """再把地址、电话、邮箱按顺序写入三张子表"""
        for table, attr in _CHILD_TABLES:
            _insert_values(conn, contact_id, table, getattr(contact, attr))
        """把新 id 写回 Contact，修改或删除时要用"""
        contact.id = contact_id
        return contact_id


def update_contact(contact: Contact) -> None:
    """按 id 更新联系人：先改主表，再把子表整体替换。"""
    """没有 id 就无法定位这条记录，直接报错"""
    if contact.id is None:
        raise ValueError("update_contact: contact.id 不能为 None")

    with _connect() as conn:
        """先更新主表里的姓名和性别"""
        conn.execute(
            "UPDATE contacts SET name = ?, gender = ? WHERE id = ?",
            (contact.name, contact.gender, contact.id),
        )
        """子表没有稳定的条目 id，直接删掉旧内容再按新列表重新插入"""
        for table, attr in _CHILD_TABLES:
            conn.execute(f"DELETE FROM {table} WHERE contact_id = ?", (contact.id,))
            _insert_values(conn, contact.id, table, getattr(contact, attr))


def delete_contact(contact_id: int) -> None:
    """删除联系人，子表数据靠外键级联一起删。"""
    with _connect() as conn:
        """只删主表；连接已开启外键，地址/电话/邮箱会被 CASCADE 删掉"""
        conn.execute("DELETE FROM contacts WHERE id = ?", (contact_id,))
