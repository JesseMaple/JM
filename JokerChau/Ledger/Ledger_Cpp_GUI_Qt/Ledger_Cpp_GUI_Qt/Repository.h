#pragma once

#include <QString>
#include "Record.h"
#include <QSqlDatabase>

// 开发中，数据库写死

class Repository {
	QString ledgerPath = "ledger.db";

	const char* createItemsTable = R"(
CREATE TABLE IF NOT EXISTS items (
    itemId       INTEGER PRIMARY KEY AUTOINCREMENT,
    itemName     TEXT NOT NULL,
    itemType     TEXT NOT NULL DEFAULT '',

    generateTime TEXT,
    fadeTime     TEXT,
    inRepoTime   TEXT,
    outRepoTime  TEXT,
    inRepo       INTEGER NOT NULL DEFAULT 0 CHECK(inRepo IN (0, 1)),

    source       TEXT,
    generator    TEXT,

    cost         INTEGER NOT NULL DEFAULT 0,
    price        INTEGER NOT NULL DEFAULT 0,
    dealPrice    INTEGER NOT NULL DEFAULT 0,

    mess         INTEGER NOT NULL DEFAULT 0,
    quality      INTEGER NOT NULL DEFAULT 0,
    preference   TEXT,

    -- Material 展开到这里
    materials    TEXT NOT NULL DEFAULT '[]',  -- JSON 数组，如 ["wood","metal"]
    physicalState INTEGER NOT NULL DEFAULT 0, -- 0 Solid, 1 Liquid, 2 Gas
    isFlammable  INTEGER NOT NULL DEFAULT 0 CHECK(isFlammable IN (0, 1)),
    isExplosive  INTEGER NOT NULL DEFAULT 0 CHECK(isExplosive IN (0, 1)),
    isToxic      INTEGER NOT NULL DEFAULT 0 CHECK(isToxic IN (0, 1)),
    isFragile    INTEGER NOT NULL DEFAULT 0 CHECK(isFragile IN (0, 1))
);
)";

    const char* createRecordsTable = R"(
CREATE TABLE IF NOT EXISTS records (
    recordId        INTEGER PRIMARY KEY AUTOINCREMENT,
    isIn            INTEGER NOT NULL CHECK(isIn IN (0, 1)), -- 1 进货，0 售出
    opeTime         TEXT NOT NULL,
    oper            TEXT NOT NULL DEFAULT '',
    obj             TEXT NOT NULL DEFAULT '',
    totalPrice      INTEGER NOT NULL DEFAULT 0,
    totalGrossProfit INTEGER NOT NULL DEFAULT 0
);
)";
    
    const char* createRecord_itemsTable = R"(
CREATE TABLE IF NOT EXISTS record_items (
    recordId INTEGER NOT NULL,
    itemId   INTEGER NOT NULL,
    quantity INTEGER NOT NULL CHECK(quantity > 0),

    PRIMARY KEY(recordId, itemId),
    FOREIGN KEY(recordId) REFERENCES records(recordId) ON DELETE CASCADE,
    FOREIGN KEY(itemId) REFERENCES items(itemId)
);
)";

    const char* databaseName = "ledger";
    const char* databasePath = "ledger.db";

public:
	enum class Error {
		NoError ,
        DBNotExists ,
        DBNotValid ,
        CannotOpenDB ,
	};

    Repository ( );

	Error addRecord ( const Record& record );

private:
    Error isDBExist ( const QSqlDatabase& dbname );
    Error ensureAllTableExist ( );
	Error ensureRecordsTableExist ( );
    Error ensureItemstableExist ( );
    Error ensureRecord_itemsTableExist ( );
};

