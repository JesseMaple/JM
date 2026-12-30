#pragma once

/*
* 该类为某件商品，包含品名、类型、货源、厂商、生产日期、到期日期、在仓日期、入仓日期、售价、成本、重量、质量、成色、材质
*/

#include <QtTypes>
#include <QDateTime>
#include "Material.h"
#include <cstddef>

class Item {
	qint64 itemId;					// 货物id

	QString itemName;				// 货物品名
	QString itemType;				// 货物类型

	QDateTime generateTime;			// 生产日期
	QDateTime fadeTime;				// 到期日期
	QDateTime inRepoTime;			// 入库时间
	QDateTime outRepoTime;			// 出库时间
	bool inRepo;					// 是否在库

	QString source;					// 货源
	QString generator;				// 生产商

	qint64 cost;					// 成本
	qint64 price;					// 价格
	qint64 dealPrice;				// 成交价格

	qint64 mess;					// 质量（m）
	qint64 quality;					// 质量（q）
	QString preference;				// 成色
	Material material;				// 材质

public:
	// 完全构造器，当四个危险属性为空时默认不危险
	Item(
		const QString& itemName, const QString& itemType,
		const QDateTime& generateTime, const QDateTime& fadeTime, const QDateTime& inRepoTime, const QDateTime& outRepoTime,
		bool inRepo,
		const QString& source, const QString& generator,
		qint64 cost, qint64 price, qint64 dealPrice, qint64 mess, qint64 quality, const QString& preference,
		const QStringList& materials, const Material::PhysicalState& state,
		bool isFlammable = false, bool isExplosive = false, bool isToxic = false, bool isFragile = false
	);

	// 重载=运算符
	bool operator==(const Item& other) const;

	// 重写qHash
	friend std::size_t qHash(const Item& item, std::size_t seed) noexcept;

	qint64 getId() const;

	void setId(qint64 id);

	QString getName() const;

	QString getType() const;

	QDateTime getGenerateTime() const;

	QDateTime getFadeTime() const;

	QDateTime getInRepoTime() const;

	QDateTime getOutRepoTime() const;

	bool isInRepo() const;

	QString getSource() const;

	QString getGenerator() const;

	qint64 getCost() const;

	qint64 getPrice() const;

	qint64 getDealPrice() const;

	qint64 getMess() const;

	qint64 getQuality() const;

	QString getPreference() const;

	Material getMaterial() const;
};