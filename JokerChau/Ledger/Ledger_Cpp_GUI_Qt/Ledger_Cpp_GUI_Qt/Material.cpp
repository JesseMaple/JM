#include "Material.h"

Material::Material (
	const QStringList& materials , const PhysicalState& state ,
	bool isFlammable , bool isExplosive , bool isToxic , bool isFragile
) : materials ( materials ) , state ( state ) ,
isFlammable ( isFlammable ) , isExplosive ( isExplosive ) , isToxic ( isToxic ) , isFragile ( isFragile ) {}