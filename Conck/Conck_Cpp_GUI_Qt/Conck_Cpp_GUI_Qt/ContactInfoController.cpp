#include "ContactInfoController.h"
#include "qnamespace.h"
#include "MainWindow.h"

ContactInfoController::ContactInfoController
(
    QRect        rect ,
    QWidget *    parent ,
    const char * title
    )
    :
    QDialog ( parent )
   ,
    rect ( rect )
    {
        MainWindow::setRectNeeded
            (
             rect . width ( ) ,
             rect . height ( ) ,
             MainWindow::rectNoTaskbar . width ( ) / rect . width ( ) ,
             this
            );
        if ( title != nullptr )
            setWindowTitle ( title );
        setWindowFlags ( Qt::Window );
    }

QRect
    ContactInfoController::getRect ( )
    {
        return this -> rect;
    }
