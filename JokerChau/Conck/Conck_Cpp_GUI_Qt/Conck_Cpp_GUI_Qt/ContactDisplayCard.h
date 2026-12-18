//
// Created by JokerChau on 2026/12/18.
//

#ifndef CONCK_CPP_GUI_QT_CONTACTDISPLAYCARD_H
#define CONCK_CPP_GUI_QT_CONTACTDISPLAYCARD_H

#include "Contact.h"
#include <QWidget>

class QMouseEvent;

class ContactDisplayCard : public QWidget
    {
            Q_OBJECT

        public:
            explicit
                ContactDisplayCard ( const Contact & contact , QWidget * parent = nullptr );

            qlonglong
                contactId ( ) const;

            bool
                isSelected ( ) const;

            void
                setSelected ( bool selected );

            // 选中时使用的完整样式表（由 MainWindow 传入 orangeCard）
            void
                setSelectedStyleSheet ( const QString & styleSheet );

        signals:
            void
                clicked ( qlonglong contactId );

        protected:
            void
                mousePressEvent ( QMouseEvent * event ) override;

        private:
            qlonglong id;
            bool      selected = false;
            QString   normalStyleSheet;
            QString   selectedStyleSheet;
    };


#endif //CONCK_CPP_GUI_QT_CONTACTDISPLAYCARD_H
