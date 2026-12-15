#ifndef CONTACTINFOCONTROLLER_H
#define CONTACTINFOCONTROLLER_H

#include <QGroupBox.h>
#include <QRect>
#include <QLayout>

class ContactInfoController : public QGroupBox {
public:
	ContactInfoController(
		QWidget* parent = nullptr, QRect* rect = nullptr,
		const char* title = nullptr) :
		QGroupBox(title, parent) {}

private:
	QRect rect;
};

#endif