//
// Created by JokerChau on 2026/12/18.
//

#ifndef CONCK_CPP_GUI_QT_CONTACT_H
#define CONCK_CPP_GUI_QT_CONTACT_H

#include <QtGlobal>
#include <QString>
#include <QStringList>
#include <cstddef>

struct Contact
    {
        qlonglong id;
        std::size_t gridIndex;
        QString name;
        QString gender;
        QStringList numbers;
        QStringList addresses = {};
        QStringList emails = {};
        QStringList groups = {};
    };

#endif //CONCK_CPP_GUI_QT_CONTACT_H
