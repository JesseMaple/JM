//
// Created by JokerChau on 2026/12/13.
//

#include "OperationWindow.h"
#include "MainWindow.h"

OperationWindow::OperationWindow(QWidget *parent, const char *title)
    :
    QDialog(parent)
    {
        if (!title)
            return;
        setWindowTitle(tr(title));
    }

OperationWindow::OperationWindow(int w, int h, int divisor, QWidget *parent, const char *title)
    :
    QDialog(parent)
    {
        if (!title)
            return;
        setWindowTitle(tr(title));
        MainWindow::setRectNeeded(w, h, divisor, this);
        setWindowFlags(Qt::Window);
    }
