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
	QHash<Item , qint64> items;			// 一条操作里物品及其数量

public:
	Record (
		const QDateTime& opeTime , const QString& oper , const QString& obj ,
		qint64 totalPrice , qint64 totalGrossProfit , const QHash<Item , qint64> items ,
		bool in = false
	);

	bool getIn ( ) const;
};

