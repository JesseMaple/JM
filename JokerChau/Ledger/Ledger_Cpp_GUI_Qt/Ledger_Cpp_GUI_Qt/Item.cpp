#include "Item.h"

Item::Item (
	const QString& itemName , const QString& itemType ,
	const QDateTime& generateTime , const QDateTime& fadeTime , const QDateTime& inRepoTime , const QDateTime& outRepoTime ,
	bool inRepo ,
	const QString& source , const QString& generator ,
	qint64 cost , qint64 price , qint64 dealPrice , qint64 mess , qint64 quality , const QString& preference ,
	const QStringList& materials , const Material::PhysicalState& state ,
	bool isFlammable , bool isExplosive , bool isToxic , bool isFragile
) : itemId( 0 ) ,
itemName ( itemName ) , itemType ( itemType ) ,
generateTime ( generateTime ) , fadeTime ( fadeTime ) , inRepoTime ( inRepoTime ) , outRepoTime ( outRepoTime ) ,
inRepo ( inRepo ) ,
source ( source ) , generator ( generator ) ,
cost ( cost ) , price ( price ) , dealPrice ( dealPrice ) , mess ( mess ) , quality ( quality ) , preference ( preference ) ,
material( materials , state , isFlammable , isExplosive , isToxic , isFragile ) {}

bool Item::operator==( const Item& other ) const {
	return itemId == other.itemId;
}

std::size_t qHash ( const Item& item , std::size_t seed ) noexcept {
	return qHash ( item.itemId , seed );
}