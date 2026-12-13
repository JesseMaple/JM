//
// Created by JokerChau on 2026/12/13.
//

#include "OperationInfo.h"
#include "MainWindow.h"

OperationInfo::OperationInfo
(
    QWidget *parent,
    QLayout *parentLayout,
    const char *title,
    QLayout *layout,
    std::unordered_map<QLineEdit *, QWidget *> *operationPairs,
    std::vector<QBoxLayout *> *boxLayouts
)
    :
    QGroupBox(title, parent)
    ,
    parentLayout(parentLayout)
    ,
    mainLayout(layout)
    ,
    operationPairs(*operationPairs)
    ,
    boxLayouts(*boxLayouts)
    {
        setTitle(title);
    }
