#pragma once

/*
* 进/出操作、操作时间、操作人、被操作人、实际操作价格（-1表示进入）
*/

#include <QString>
#include "Item.h"
#include <QDateTime>
#include <QtTypes>
#include <QHash>

class Record {
	bool in;							// 操作是否为入库
	qint64 recordId;					// 记录id

	QDateTime opeTime;					// 操作时间
	QString oper;						// 操作者
	QString obj;						// 接受操作者（被进货方/顾客）

	qint64 totalPrice;					// 一条操作的总价
	qint64 totalGrossProfit;			// 总毛利
	QHash<Item, qint64> items;			// 一条操作里物品及其数量

	/*
	recordId        INTEGER PRIMARY KEY AUTOINCREMENT,
	isIn            INTEGER NOT NULL CHECK(isIn IN (0, 1)), -- 1 进货，0 售出
	opeTime         TEXT NOT NULL,
	oper            TEXT NOT NULL DEFAULT '',
	obj             TEXT NOT NULL DEFAULT '',
	totalPrice      INTEGER NOT NULL DEFAULT 0,
	totalGrossProfit INTEGER NOT NULL DEFAULT 0
	*/

	/*
	recordId INTEGER NOT NULL,
	itemId   INTEGER NOT NULL,
	quantity INTEGER NOT NULL CHECK(quantity > 0),

	PRIMARY KEY(recordId, itemId),
	FOREIGN KEY(recordId) REFERENCES records(recordId) ON DELETE CASCADE,
	FOREIGN KEY(itemId) REFERENCES items(itemId)
	*/

public:
	Record(
		const QDateTime& opeTime, const QString& oper, const QString& obj,
		qint64 totalPrice, qint64 totalGrossProfit, const QHash<Item, qint64> items,
		bool in = false
	);

	qint64 getId() const;

	bool getIn() const;

	QDateTime getOpeTime() const;

	QString getOper() const;

	QString getObj() const;

	qint64 getTotalPrice() const;

	qint64 getTotalGrossProfit() const;
};

