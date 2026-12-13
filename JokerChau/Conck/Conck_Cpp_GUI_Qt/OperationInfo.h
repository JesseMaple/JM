//
// Created by JokerChau on 2026/12/13.
//

#ifndef CONCK_CPP_GUI_QT_OPERATIONINFO_H
#define CONCK_CPP_GUI_QT_OPERATIONINFO_H

#include <QGroupBox>
#include <vector>
#include <unordered_map>
#include <QLineEdit>
#include <QWidget>
#include <QBoxLayout>

class OperationInfo : public QGroupBox
    {
        Q_OBJECT

    private:
        QLayout *parentLayout;
        QLayout *mainLayout;
        std::unordered_map<QLineEdit *, QWidget *> operationPairs;
        std::vector<QBoxLayout *> boxLayouts;

    public:
        OperationInfo
        (
            QWidget *parent,
            QLayout *parentLayout = nullptr,
            const char *title = nullptr,
            QLayout *mainLayout = nullptr,
            std::unordered_map<QLineEdit *, QWidget *> *operationPairs = nullptr,
            std::vector<QBoxLayout *> *boxLayouts = nullptr
        );
    };


#endif //CONCK_CPP_GUI_QT_OPERATIONINFO_H
