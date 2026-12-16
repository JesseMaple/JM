//
// Created by JokerChau on 2026/12/16.
//

#ifndef CONCK_CPP_GUI_QT_CICER_H
#define CONCK_CPP_GUI_QT_CICER_H

#include "ContactInfoController.h"
#include <QRect>
#include <QString>
#include <QStringList>

class QLineEdit;
class QLayout;

class CICer : public ContactInfoController
    {
            Q_OBJECT

        public:
            explicit
                CICer ( QWidget * parent = nullptr , const char * title = nullptr );

            QString nameText ( ) const;
            QString genderText ( ) const;
            QStringList numberTexts ( ) const;
            QStringList addressTexts ( ) const;
            QStringList emailTexts ( ) const;

        private:
            void addTip ( QLineEdit * edit , QLayout * layout );
            void ensure ( );

            QLineEdit * nameEdit           = nullptr;
            QLineEdit * genderEdit         = nullptr;
            QLineEdit * numberEdit         = nullptr;
            QLineEdit * addressEdit        = nullptr;
            QLineEdit * emailEdit          = nullptr;
            QLayout *   numberDisplayLayout  = nullptr;
            QLayout *   addressDisplayLayout = nullptr;
            QLayout *   emailDisplayLayout   = nullptr;

            QString     name_;
            QString     gender_;
            QStringList numbers_;
            QStringList addresses_;
            QStringList emails_;
    };


#endif //CONCK_CPP_GUI_QT_CICER_H
