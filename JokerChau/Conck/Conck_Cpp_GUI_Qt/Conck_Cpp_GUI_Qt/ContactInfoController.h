#ifndef CONTACTINFOCONTROLLER_H
#define CONTACTINFOCONTROLLER_H

#include <QGroupBox.h>
#include <QRect>
#include <QLayout>

class ContactInfoController : public QGroupBox {
	Q_OBJECT
public:
	ContactInfoController(
		QWidget* parent = nullptr, QRect* rect = nullptr,
		const char* title = nullptr);

private:
	QRect rect;
};

#endif