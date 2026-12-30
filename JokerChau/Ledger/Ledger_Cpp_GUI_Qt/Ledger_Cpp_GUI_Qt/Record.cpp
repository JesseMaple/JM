#include "Record.h"

Record::Record (
	const QDateTime& opeTime , const QString& oper , const QString& obj ,
	qint64 totalPrice , qint64 totalGrossProfit , const QHash<Item , qint64> items ,
	bool in
) :
	opeTime ( opeTime ) , oper ( oper ) , obj ( obj ) ,
	totalPrice ( totalPrice ) , totalGrossProfit ( totalGrossProfit ) , items ( items ) ,
	in ( in ) , recordId ( 0 ) {}

qint64 Record::getId() const { return this->recordId; }

bool Record::getIn ( ) const { return in; }

QDateTime Record::getOpeTime() const { return this->opeTime; }

QString Record::getOper() const { return this->oper; }

QString Record::getObj() const { return this->obj; }

qint64 Record::getTotalPrice() const { return this->totalPrice; }

qint64 Record::getTotalGrossProfit() const { return this->totalGrossProfit; }