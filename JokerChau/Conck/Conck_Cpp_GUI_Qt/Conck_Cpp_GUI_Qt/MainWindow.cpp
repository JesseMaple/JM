//
// Created by JokerChau on 2026/12/13.
//

#include "MainWindow.h"
#include <QScreen>
#include <QGuiApplication>
#include <algorithm>
#include <QApplication>
#include <QVBoxLayout>
#include <QHBoxLayout>
#include <QLabel>
#include <QLineEdit>
#include <QPushButton>
#include <QScrollArea>
#include "ContactInfoController.h"

MainWindow::MainWindow ( QWidget * parent )
    :
    QMainWindow ( parent )
    {
        setRectNeeded ( );
        setGeometry ( MainWindow::usedRect );
        setWindowTitle ( "Conck_Cpp_GUI_Qt" );

        centralWidget = new QWidget;
        setCentralWidget ( centralWidget );
        centralWidget -> setStyleSheet ( "background: #f5f5f5;" );
        auto * centralLayout = new QVBoxLayout ( centralWidget );

        centralLayout -> addStretch ( 5 );
        setTopArea ( centralLayout , 2 );
        centralLayout -> addStretch ( 5 );
        setMidArea ( centralLayout , 36 );
        centralLayout -> addStretch ( 5 );
        setBottomArea ( centralLayout , 2 );
        centralLayout -> addStretch ( 5 );

        centralWidget -> show ( );
    }

void
    MainWindow::setRectNeeded ( )
    {
        auto * screen  = QGuiApplication::primaryScreen ( );
        rectNoTaskbar  = screen -> availableGeometry ( );
        auto usedWidth = std::min < int >
            (
             rectNoTaskbar . width ( ) ,
             std::max < int >
             (
              rectNoTaskbar . width ( ) / 2 ,
              800
             )
            );
        auto usedHeight = std::min < int >
            (
             rectNoTaskbar . height ( ) ,
             std::max < int >
             (
              rectNoTaskbar . height ( ) / 2 ,
              600
             )
            );
        auto usedX = rectNoTaskbar . x ( ) + ( rectNoTaskbar . width ( ) - usedWidth ) / 2;
        auto usedY = rectNoTaskbar . y ( ) + ( rectNoTaskbar . height ( ) - usedHeight ) / 2;
        usedRect   = QRect ( usedX , usedY , usedWidth , usedHeight );
    }

void
    MainWindow::setRectNeeded ( const int w , const int h , const int divisor , QWidget * widget )
    {
        if ( ! widget )
            return;
        auto usedWidth = std::min < int >
            (
             rectNoTaskbar . width ( ) ,
             std::max < int >
             (
              rectNoTaskbar . width ( ) / divisor ,
              w
             )
            );
        auto usedHeight = std::min < int >
            (
             rectNoTaskbar . height ( ) ,
             std::max < int >
             (
              rectNoTaskbar . height ( ) / divisor ,
              h
             )
            );
        auto usedX = rectNoTaskbar . x ( ) + ( rectNoTaskbar . width ( ) - usedWidth ) / 2;
        auto usedY = rectNoTaskbar . y ( ) + ( rectNoTaskbar . height ( ) - usedHeight ) / 2;
        widget -> setGeometry ( usedX , usedY , usedWidth , usedHeight );
    }

void
    MainWindow::setTopArea ( QBoxLayout * layout , int stretchFactor )
    {
        auto * mainLayout    = new QHBoxLayout;
        auto * inputLayout   = new QHBoxLayout;
        auto * promptLabel   = new QLabel;
        auto * inputEdit     = new QLineEdit;
        auto * refreshButton = new QPushButton;

        layout -> addLayout ( mainLayout , stretchFactor );
        mainLayout -> addStretch ( 3 );
        mainLayout -> addLayout ( inputLayout , 9 );
        inputLayout -> addWidget ( promptLabel );
        inputLayout -> addWidget ( inputEdit );
        mainLayout -> addWidget ( refreshButton , 1 );
        mainLayout -> addStretch ( 3 );
        inputEdit -> setSizePolicy ( QSizePolicy::Expanding , QSizePolicy::Expanding );
        refreshButton -> setSizePolicy ( QSizePolicy::Expanding , QSizePolicy::Expanding );

        promptLabel -> setText ( tr ( "搜索：" ) );
        inputEdit -> setPlaceholderText ( tr ( "请输入联系人信息……" ) );
        refreshButton -> setText ( tr ( "刷新" ) );
        inputEdit -> setStyleSheet ( skyCard );
        refreshButton -> setStyleSheet ( skyCard );
        ShadowMaker shadowMaker;
        inputEdit -> setGraphicsEffect ( shadowMaker ( ) );
        refreshButton -> setGraphicsEffect ( shadowMaker ( ) );
        connect
            (
             inputEdit ,
             & QLineEdit::editingFinished ,
             this ,
             [this, inputEdit]
                 {
                     refreshContactsDisplayArea ( inputEdit -> text ( ) );
                 }
            );
        connect
            (
             refreshButton ,
             & QPushButton::clicked ,
             this ,
             [this]
                 {
                     refreshContactsDisplayArea ( "" );
                 }
            );
    }

void
    MainWindow::setMidArea ( QBoxLayout * layout , int stretchFactor )
    {
        auto * scroll = new QScrollArea;
        scroll -> setWidgetResizable ( true );
        scroll -> setFrameShape ( QFrame::NoFrame );

        auto * content = new QWidget;
        auto * grid    = new QGridLayout ( content );

        scroll -> setWidget ( content );
        layout -> addWidget ( scroll , stretchFactor );

        contactGrid = grid;
    }

void
    MainWindow::setBottomArea ( QBoxLayout * layout , int stretchFactor )
    {
        auto *      mainLayout   = new QHBoxLayout;
        auto *      addButton    = new QPushButton;
        auto *      deleteButton = new QPushButton;
        auto *      updateButton = new QPushButton;
        ShadowMaker shadowMaker;

        layout -> addLayout ( mainLayout , stretchFactor );
        mainLayout -> addStretch ( 6 );
        mainLayout -> addWidget ( addButton , 4 );
        mainLayout -> addStretch ( 6 );
        mainLayout -> addWidget ( deleteButton , 4 );
        mainLayout -> addStretch ( 6 );
        mainLayout -> addWidget ( updateButton , 4 );
        mainLayout -> addStretch ( 6 );
        addButton -> setSizePolicy ( QSizePolicy::Expanding , QSizePolicy::Expanding );
        deleteButton -> setSizePolicy ( QSizePolicy::Expanding , QSizePolicy::Expanding );
        updateButton -> setSizePolicy ( QSizePolicy::Expanding , QSizePolicy::Expanding );

        addButton -> setText ( tr ( "添加" ) );
        deleteButton -> setText ( tr ( "删除" ) );
        updateButton -> setText ( tr ( "修改" ) );
        addButton -> setStyleSheet ( skyCard );
        deleteButton -> setStyleSheet ( skyCard );
        updateButton -> setStyleSheet ( skyCard );
        addButton -> setGraphicsEffect ( shadowMaker ( ) );
        deleteButton -> setGraphicsEffect ( shadowMaker ( ) );
        updateButton -> setGraphicsEffect ( shadowMaker ( ) );
        connect ( addButton , & QPushButton::clicked , this , & MainWindow::addContact );
        connect ( deleteButton , & QPushButton::clicked , this , & MainWindow::deleteContact );
        connect ( updateButton , & QPushButton::clicked , this , & MainWindow::updateContact );
    }

void
    MainWindow::refreshContactsDisplayArea ( const QString & info ) { }

void
    MainWindow::addContact ( )
    {
        auto * cic = new ContactInfoController ( QRect ( 0 , 0 , 400 , 600 ) , this , "添加联系人" );
        cic->exec();
    }

void
    MainWindow::deleteContact ( ) { }

void
    MainWindow::updateContact ( ) { }
