#include "Material.h"

Material::Material (
	const QStringList& materials , const PhysicalState& state ,
	bool isFlammable , bool isExplosive , bool isToxic , bool isFragile
) : materials ( materials ) , state ( state ) ,
isFlammable ( isFlammable ) , isExplosive ( isExplosive ) , isToxic ( isToxic ) , isFragile ( isFragile ) {}

QStringList Material::getMaterials() const {
	return this->materials;
}

bool Material::flammable() const {
	return this->isFlammable;
}

bool Material::explosive() const {
	return this->isExplosive;
}

bool Material::toxic() const {
	return this->isToxic;
}

bool Material::fragile() const {
	return this->isFragile;
}

Material::PhysicalState Material::getState() const {
	return this->state;
}