#pragma once

// 是否易燃易爆、是否有毒、是否易碎

#include <QStringList>

class Material {
public:
	enum class PhysicalState {
		Solid = 0,
		Liquid ,
		Gas
	};

	// 全构造器，四个危险属性默认无
	Material (
		const QStringList& materials , const PhysicalState& state ,
		bool isFlammable = false , bool isExplosive = false , bool isToxic = false , bool isFragile = false
	);

	QStringList getMaterials() const;

	bool flammable() const;

	bool explosive() const;

	bool toxic() const;

	bool fragile() const;

	PhysicalState getState() const;

private:
	QStringList materials;			// 材质列表
	bool isFlammable;				// 是否易燃
	bool isExplosive;				// 是否易爆
	bool isToxic;					// 是否有毒
	bool isFragile;					// 是否易碎
	PhysicalState state;			// 物理状态
};

