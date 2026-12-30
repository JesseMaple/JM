#include "Item.h"

// 为物品id默认赋值0
Item::Item(
	const QString& itemName, const QString& itemType,
	const QDateTime& generateTime, const QDateTime& fadeTime, const QDateTime& inRepoTime, const QDateTime& outRepoTime,
	bool inRepo,
	const QString& source, const QString& generator,
	qint64 cost, qint64 price, qint64 dealPrice, qint64 mess, qint64 quality, const QString& preference,
	const QStringList& materials, const Material::PhysicalState& state,
	bool isFlammable, bool isExplosive, bool isToxic, bool isFragile
) : itemId(0),
itemName(itemName), itemType(itemType),
generateTime(generateTime), fadeTime(fadeTime), inRepoTime(inRepoTime), outRepoTime(outRepoTime),
inRepo(inRepo),
source(source), generator(generator),
cost(cost), price(price), dealPrice(dealPrice), mess(mess), quality(quality), preference(preference),
material(materials, state, isFlammable, isExplosive, isToxic, isFragile) {}

// 通过id判断是否为同一个
bool Item::operator==(const Item& other) const {
	return itemId == other.itemId;
}

// 通过item.id和seed进行qHash
std::size_t qHash(const Item& item, std::size_t seed) noexcept {
	return qHash(item.itemId, seed);
}

qint64 Item::getId() const {
	return this->itemId;
}

void Item::setId(qint64 id) {
	this->itemId = id;
}

QString Item::getName() const {
	return this->itemName;
}

QString Item::getType() const {
	return this->itemType;
}

QDateTime Item::getGenerateTime() const {
	return this->generateTime;
}

QDateTime Item::getFadeTime() const {
	return this->fadeTime;
}

QDateTime Item::getInRepoTime() const {
	return this->inRepoTime;
}

QDateTime Item::getOutRepoTime() const {
	return this->outRepoTime;
}

bool Item::isInRepo() const {
	return this->inRepo;
}

QString Item::getSource() const {
	return this->source;
}

QString Item::getGenerator() const {
	return this->generator;
}

qint64 Item::getCost() const {
	return this->cost;
}

qint64 Item::getPrice() const {
	return this->price;
}

qint64 Item::getDealPrice() const {
	return this->dealPrice;
}

qint64 Item::getMess() const {
	return this->mess;
}

qint64 Item::getQuality() const {
	return this->quality;
}

QString Item::getPreference() const {
	return this->preference;
}

Material Item::getMaterial() const {
	return this->material;
}