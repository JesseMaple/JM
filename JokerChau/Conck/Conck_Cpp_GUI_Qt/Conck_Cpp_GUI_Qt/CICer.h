//
// Created by JokerChau on 2026/12/16.
//

#ifndef CONCK_CPP_GUI_QT_CICER_H
#define CONCK_CPP_GUI_QT_CICER_H

#include "ContactInfoController.h"
#include <QRect>
#include <QString>
#include <QStringList>
#include <QShowEvent>
#include <QScrollArea>

class QLineEdit;
class QLayout;
class QEvent;

class CICer : public ContactInfoController
    {
            Q_OBJECT

        public:
            explicit
                CICer ( QWidget * parent = nullptr , const char * title = nullptr );

            QString
                nameText ( ) const;

            QString
                genderText ( ) const;

            QStringList
                numberTexts ( ) const;

            QStringList
                addressTexts ( ) const;

            QStringList
                emailTexts ( ) const;

            QStringList
                groupTexts ( ) const;

        private:
            void
                addTip ( QLineEdit * edit , QLayout * layout );

            void
                ensure ( );

            const char * CICerStyle = R"(
    QLineEdit {
        border: 1px solid #c8c8c8;
        border-radius: 10px;
        padding: 4px 8px;
        background: white;
    }
    QLineEdit:focus {
        border: 1px solid #0078d7;
    }
)";

            QScrollArea * scrollArea = nullptr;

            QLineEdit * nameEdit             = nullptr;
            QLineEdit * genderEdit           = nullptr;
            QLineEdit * numberEdit           = nullptr;
            QLineEdit * addressEdit          = nullptr;
            QLineEdit * emailEdit            = nullptr;
            QLineEdit * groupEdit            = nullptr;
            QLayout *   numberDisplayLayout  = nullptr;
            QLayout *   addressDisplayLayout = nullptr;
            QLayout *   emailDisplayLayout   = nullptr;
            QLayout *   groupDisplayLayout   = nullptr;

            QString     name_;
            QString     gender_;
            QStringList numbers_;
            QStringList addresses_;
            QStringList emails_;
            QStringList groups_;

        protected:
            void
                showEvent ( QShowEvent * event ) override;

            bool
                eventFilter ( QObject * watched , QEvent * event ) override;
    };


#endif //CONCK_CPP_GUI_QT_CICER_H
