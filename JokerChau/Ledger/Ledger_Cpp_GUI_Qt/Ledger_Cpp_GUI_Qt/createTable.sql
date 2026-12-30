CREATE TABLE IF NOT EXISTS items (
    item_id       INTEGER PRIMARY KEY AUTOINCREMENT,
    item_name     TEXT NOT NULL,
    item_type     TEXT NOT NULL DEFAULT '',

    generate_time TEXT,
    fade_time     TEXT,
    in_repo_time   TEXT,
    out_repo_time  TEXT,
    in_repo       INTEGER NOT NULL DEFAULT 0 CHECK(in_repo IN (0, 1)),

    source       TEXT,
    generator    TEXT,

    cost         INTEGER NOT NULL DEFAULT 0,
    price        INTEGER NOT NULL DEFAULT 0,
    deal_price    INTEGER NOT NULL DEFAULT 0,

    mess         INTEGER NOT NULL DEFAULT 0,
    quality      INTEGER NOT NULL DEFAULT 0,
    preference   TEXT,

    -- Material 展开到这里
    materials    TEXT NOT NULL DEFAULT '[]',  -- JSON 数组，如 ["wood","metal"]
    physical_state INTEGER NOT NULL DEFAULT 0, -- 0 Solid, 1 Liquid, 2 Gas
    is_flammable  INTEGER NOT NULL DEFAULT 0 CHECK(is_flammable IN (0, 1)),
    is_explosive  INTEGER NOT NULL DEFAULT 0 CHECK(is_explosive IN (0, 1)),
    is_toxic      INTEGER NOT NULL DEFAULT 0 CHECK(is_toxic IN (0, 1)),
    is_fragile    INTEGER NOT NULL DEFAULT 0 CHECK(is_fragile IN (0, 1))
);

CREATE TABLE IF NOT EXISTS records (
    record_id        INTEGER PRIMARY KEY AUTOINCREMENT,
    is_in            INTEGER NOT NULL CHECK(is_in IN (0, 1)), -- 1 进货，0 售出
    ope_time         TEXT NOT NULL,
    oper            TEXT NOT NULL DEFAULT '',
    obj             TEXT NOT NULL DEFAULT '',
    total_price      INTEGER NOT NULL DEFAULT 0,
    total_gross_profit INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS record_items (
    record_id INTEGER NOT NULL,
    item_id   INTEGER NOT NULL,
    quantity INTEGER NOT NULL CHECK(quantity > 0),

    PRIMARY KEY(record_id, item_id),
    FOREIGN KEY(record_id) REFERENCES records(record_id) ON DELETE CASCADE,
    FOREIGN KEY(item_id) REFERENCES items(item_id)
);