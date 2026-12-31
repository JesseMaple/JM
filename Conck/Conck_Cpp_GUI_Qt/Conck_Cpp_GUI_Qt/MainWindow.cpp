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
#include "CICer.h"
#include <QComboBox>
#include "Contact.h"
#include <QList>
#include "ContactEventHandler.h"
#include "ContactDisplayCard.h"
#include <QMessageBox>
#include <QResizeEvent>
#include <QTimer>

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
        centralLayout = new QVBoxLayout ( centralWidget );

        // 布局中心区域
        centralLayout -> addStretch ( 5 );
        setTopArea ( 2 );
        centralLayout -> addStretch ( 5 );
        setMidArea ( 36 );
        centralLayout -> addStretch ( 5 );
        setBottomArea ( 2 );
        centralLayout -> addStretch ( 5 );

        // 刷新联系人避免刚进应用不显示联系人
        refreshContactsDisplayArea ( );

        centralWidget -> show ( );
    }

QRect
    MainWindow::computeRectNeeded ( int w , int h , int divisor )
    {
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
        return { usedX , usedY , usedWidth , usedHeight };
    }

void // 设置主窗口大小
    MainWindow::setRectNeeded ( )
    {
        auto * screen = QGuiApplication::primaryScreen ( );
        rectNoTaskbar = screen -> availableGeometry ( );
        usedRect      = computeRectNeeded ( 800 , 600 , 2 );
    }

void
    MainWindow::setRectNeeded ( const int w , const int h , const int divisor , QWidget * widget )
    {
        if ( ! widget )
            return;
        widget -> setGeometry ( computeRectNeeded ( w , h , divisor ) );
    }

void
    MainWindow::setTopArea ( int stretchFactor )
    {
        auto * mainLayout    = new QHBoxLayout;
        auto * inputLayout   = new QHBoxLayout;
        auto * promptLabel   = new QLabel;
        auto * inputEdit     = new QLineEdit;
        auto * refreshButton = new QPushButton;

        // 设置布局
        centralLayout -> addLayout ( mainLayout , stretchFactor );
        mainLayout -> addStretch ( 3 );
        mainLayout -> addLayout ( inputLayout , 9 );
        inputLayout -> addWidget ( promptLabel );
        inputLayout -> addWidget ( inputEdit );
        mainLayout -> addWidget ( refreshButton , 1 );
        mainLayout -> addStretch ( 3 );
        inputEdit -> setSizePolicy ( QSizePolicy::Expanding , QSizePolicy::Expanding );
        refreshButton -> setSizePolicy ( QSizePolicy::Expanding , QSizePolicy::Expanding );

        // 设置视觉效果与行为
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
                     inputEdit -> clear ( );
                     refreshContactsDisplayArea ( inputEdit -> text ( ) );
                 }
            );
        connect
            (
             refreshButton ,
             & QPushButton::clicked ,
             this ,
             [this, inputEdit]
                 {
                     inputEdit -> clear ( );
                     refreshContactsDisplayArea ( );
                 }
            );
    }

void
    MainWindow::setMidArea ( int stretchFactor )
    {
        // 滚动
        auto * scroll = new QScrollArea;
        scroll -> setWidgetResizable ( true );
        scroll -> setFrameShape ( QFrame::NoFrame );

        auto * content = new QWidget;
        auto * grid    = new QGridLayout ( content );
        grid -> setSizeConstraint ( QLayout::SetMinimumSize );
        grid -> setAlignment ( Qt::AlignTop | Qt::AlignLeft );

        scroll -> setWidget ( content );
        centralLayout -> addWidget ( scroll , stretchFactor );

        contactGrid   = grid;
        contactScroll = scroll;
    }

void
    MainWindow::setBottomArea ( int stretchFactor )
    {
        auto *      mainLayout   = new QHBoxLayout;
        auto *      addButton    = new QPushButton;
        auto *      deleteButton = new QPushButton;
        auto *      updateButton = new QPushButton;
        ShadowMaker shadowMaker;

        // 设置布局
        centralLayout -> addLayout ( mainLayout , stretchFactor );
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

        // 设置视觉效果和行为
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

void // 刷新联系人
    MainWindow::refreshContactsDisplayArea ( const QString & info )
    {
        QString             filepath = "contact.db";
        ContactEventHandler ceh ( filepath );
        QList < Contact >   contacts = ceh . loadContacts ( info );
        selectedCard                 = nullptr;

        // 清掉上一次显示的卡片
        while ( contactGrid -> count ( ) > 0 )
            {
                QLayoutItem * item = contactGrid -> takeAt ( 0 );
                if ( item -> widget ( ) )
                    {
                        item -> widget ( ) -> deleteLater ( );
                    }
                delete item;
            }
        for ( int row = 0 ; row < contactGrid -> rowCount ( ) ; ++ row )
            {
                contactGrid -> setRowStretch ( row , 0 );
                contactGrid -> setRowMinimumHeight ( row , 0 );
            }

        for ( int i = 0 ; i < contacts . size ( ) ; ++ i )
            {
                auto * card = new ContactDisplayCard ( contacts [ i ] );
                card -> setSelectedStyleSheet ( orangeCard );
                connect
                    (
                     card ,
                     & ContactDisplayCard::clicked ,
                     this ,
                     [ this , card ] ( qlonglong )
                         {
                             onContactCardClicked ( card );
                         }
                    );
                contactGrid -> addWidget ( card , i / 2 , i % 2 , Qt::AlignTop | Qt::AlignLeft );
            }

        contactGrid -> setColumnStretch ( 0 , 0 );
        contactGrid -> setColumnStretch ( 1 , 0 );
        // 按滚动区可视宽高的一半给卡片定尺寸；滚动条出现后下一轮事件循环再校正一次
        updateCardSizes ( );
        QTimer::singleShot ( 0 , this , [ this ] { updateCardSizes ( ); } );
    }

void
    MainWindow::updateCardSizes ( )
    {
        if ( ! contactGrid || ! contactScroll )
            {
                return;
            }

        const int      spacing         = std::max ( 0 , contactGrid -> horizontalSpacing ( ) );
        const int      verticalSpacing = std::max ( 0 , contactGrid -> verticalSpacing ( ) );
        const QMargins margins         = contactGrid -> contentsMargins ( );

        const int viewportWidth  = contactScroll -> viewport ( ) -> width ( );
        const int viewportHeight = contactScroll -> viewport ( ) -> height ( );
        const int usableWidth    = viewportWidth - margins . left ( ) - margins . right ( ) - spacing;
        const int usableHeight   = viewportHeight - margins . top ( ) - margins . bottom ( ) - verticalSpacing;

        const int cardWidth  = std::max ( 120 , usableWidth / 2 );
        const int cardHeight = std::max ( 120 , usableHeight / 2 );

        for ( int i = 0 ; i < contactGrid -> count ( ) ; ++ i )
            {
                QLayoutItem * item = contactGrid -> itemAt ( i );
                if ( ! item )
                    {
                        continue;
                    }
                if ( auto * card = dynamic_cast < ContactDisplayCard * > ( item -> widget ( ) ) )
                    {
                        card -> setFixedSize ( cardWidth , cardHeight );
                    }
            }
    }

void
    MainWindow::resizeEvent ( QResizeEvent * event )
    {
        QMainWindow::resizeEvent ( event );
        updateCardSizes ( );
        QTimer::singleShot ( 0 , this , [ this ] { updateCardSizes ( ); } );
    }

void
    MainWindow::onContactCardClicked ( ContactDisplayCard * card )
    {
        if ( ! card || card == selectedCard )
            {
                return;
            }
        if ( selectedCard )
            {
                selectedCard -> setSelected ( false );
            }
        selectedCard = card;
        selectedCard -> setSelected ( true );
    }

void
    MainWindow::addContact ( )
    {
        auto * cicer = new CICer ( this , "添加联系人" );
        cicer -> exec ( );
        refreshContactsDisplayArea ( );
    }

void
    MainWindow::deleteContact ( )
    {
        if ( selectedCard == nullptr )
            {
                QMessageBox::warning ( this , tr ( "提示" ) , tr ( "请先选择联系人" ) );
                return;
            }
        const qlonglong id    = selectedCard -> contactId ( );
        const auto      reply = QMessageBox::question
            (
             this ,
             tr ( "确认" ) ,
             tr ( "确定要删除选中的联系人吗？" ) ,
             QMessageBox::Yes | QMessageBox::No ,
             QMessageBox::No
            );
        if ( reply != QMessageBox::Yes )
            {
                return;
            }

        QString             filepath = "contact.db";
        ContactEventHandler ceh ( filepath );
        if ( ! ceh . deleteContact ( id ) )
            {
                QMessageBox::warning ( this , tr ( "提示" ) , tr ( "删除失败" ) );
                return;
            }
        refreshContactsDisplayArea ( );
    }

void
    MainWindow::updateContact ( )
    {
        if ( selectedCard == nullptr )
            {
                QMessageBox::warning ( this , tr ( "提示" ) , tr ( "请先选择联系人" ) );
                return;
            }
        const qlonglong id = selectedCard -> contactId ( );

        QString             filepath = "contact.db";
        ContactEventHandler ceh ( filepath );
        const QList < Contact > contacts = ceh . loadContacts ( );
        const Contact *          target   = nullptr;
        for ( const Contact & contact : contacts )
            {
                if ( contact . id == id )
                    {
                        target = & contact;
                        break;
                    }
            }
        if ( target == nullptr )
            {
                QMessageBox::warning ( this , tr ( "提示" ) , tr ( "未找到所选联系人" ) );
                refreshContactsDisplayArea ( );
                return;
            }

        auto * cicer = new CICer ( this , "修改联系人" );
        cicer -> loadContact ( * target );
        if ( cicer -> exec ( ) == QDialog::Accepted )
            {
                refreshContactsDisplayArea ( );
            }
        cicer -> deleteLater ( );
    }
