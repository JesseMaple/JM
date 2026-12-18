//
// Created by JokerChau on 2026/12/18.
//

#ifndef CONCK_CPP_GUI_QT_CONTACTEVENTHANDLER_H
#define CONCK_CPP_GUI_QT_CONTACTEVENTHANDLER_H

#include <QString>
#include <QStringList>
#include <QList>
#include "Contact.h"

class ContactEventHandler
    {
        private:
            QString filepath;

        public:
            ContactEventHandler ( QString & filepath );

            bool
                saveContact
                (
                    QString &           name ,
                    const QStringList & numbers ,
                    bool                careGender = false ,
                    bool                male       = true ,
                    const QStringList & addresses  = { } ,
                    const QStringList & emails     = { } ,
                    const QStringList & groups     = { }
                    );

            bool
                saveContact ( Contact & contact );

            bool
                deleteContact ( qlonglong id );

            bool
                updateContact ( Contact & contact );

            // keyword 为空时返回全部；否则按姓名/性别/号码/邮箱/地址/分组模糊匹配
            QList<Contact>
                loadContacts ( const QString & keyword = QString ( ) );
    };


#endif //CONCK_CPP_GUI_QT_CONTACTEVENTHANDLER_H
