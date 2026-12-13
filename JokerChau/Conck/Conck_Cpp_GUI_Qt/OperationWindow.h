//
// Created by JokerChau on 2026/12/13.
//

#ifndef CONCK_CPP_GUI_QT_OPERATIONWINDOW_H
#define CONCK_CPP_GUI_QT_OPERATIONWINDOW_H

#include <QDialog>

class OperationWindow : public QDialog
    {
        Q_OBJECT

    public:
        OperationWindow(QWidget *parent = nullptr, const char *title = nullptr);
        OperationWindow(int w, int h, int divisor, QWidget *parent = nullptr, const char *title = nullptr);
    };

#endif //CONCK_CPP_GUI_QT_OPERATIONWINDOW_H
