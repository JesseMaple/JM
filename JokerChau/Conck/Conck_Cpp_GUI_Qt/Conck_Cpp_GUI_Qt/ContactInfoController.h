#ifndef CONTACTINFOCONTROLLER_H
#define CONTACTINFOCONTROLLER_H

#include <QDialog>
#include <QRect>
#include <QLayout>

class ContactInfoController : public QDialog
    {
            Q_OBJECT

        public:
            ContactInfoController
            (
                QRect        rect ,
                QWidget *    parent = nullptr ,
                const char * title  = nullptr
                );

            QRect
                getRect ( );

        private:
            QRect rect;
    };

#endif
