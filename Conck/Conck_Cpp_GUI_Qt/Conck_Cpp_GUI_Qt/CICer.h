//
// Created by JokerChau on 2026/12/16.
//

#ifndef CONCK_CPP_GUI_QT_CICER_H
#define CONCK_CPP_GUI_QT_CICER_H

#include "ContactInfoController.h"
#include "Contact.h"
#include <QRect>
#include <QString>
#include <QStringList>
#include <QShowEvent>
#include <QScrollArea>
#include <vector>

class QLineEdit;
class QComboBox;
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

            // 用于“修改联系人”：把联系人数据填进界面，确认时走 updateContact
            void
                loadContact ( const Contact & contact );

        private:
            void
                addTip ( QLineEdit * edit , QLayout * layout );

            void
                ensure ( );

            void
                setTabOrders ( std::vector < QWidget * > & widgets );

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
            QComboBox * genderChooser        = nullptr;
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

            qlonglong   editingId = 0;     // 0 表示新增，非 0 表示正在修改该 id

        protected:
            void
                showEvent ( QShowEvent * event ) override;

            bool
                eventFilter ( QObject * watched , QEvent * event ) override;
    };


#endif //CONCK_CPP_GUI_QT_CICER_H
