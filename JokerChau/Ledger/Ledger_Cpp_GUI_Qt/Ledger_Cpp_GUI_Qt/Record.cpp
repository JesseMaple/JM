#include "Record.h"

Record::Record (
	const QDateTime& opeTime , const QString& oper , const QString& obj ,
	qint64 totalPrice , qint64 totalGrossProfit , const QHash<Item , qint64> items ,
	bool in
) :
	opeTime ( opeTime ) , oper ( oper ) , obj ( obj ) ,
	totalPrice ( totalPrice ) , totalGrossProfit ( totalGrossProfit ) , items ( items ) ,
	in ( in ) , recordId ( 0 ) {}

bool Record::getIn ( ) const { return in; }