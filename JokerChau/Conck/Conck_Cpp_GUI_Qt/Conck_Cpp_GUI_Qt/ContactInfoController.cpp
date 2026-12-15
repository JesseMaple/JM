#include "ContactInfoController.h"
#include "qnamespace.h"

ContactInfoController::ContactInfoController(
	QWidget* parent = nullptr, QRect* rect = nullptr,
	const char* title = nullptr) {
	if (rect != nullptr) setGeometry(*rect);
}