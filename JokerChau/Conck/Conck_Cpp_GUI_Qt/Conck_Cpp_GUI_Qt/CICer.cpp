//
// Created by JokerChau on 2026/12/16.
//

#include "CICer.h"
#include <QGroupBox>
#include <QVBoxLayout>
#include <QHBoxLayout>
#include <QScrollArea>
#include <QWidget>
#include <QLineEdit>
#include <QComboBox>
#include <QPushButton>
#include <QLabel>
#include <QLayout>
#include <QMessageBox>
#include <QStringList>
#include <utility>
#include <QLayoutItem>

// 展示区：滚动区 + 内部容器 + 垂直布局，与 Python 版结构一致
static std::pair < QScrollArea * , QVBoxLayout * >
    makeDisplayArea ( )
    {
        auto * area = new QScrollArea;
        area -> setWidgetResizable ( true );
        area -> setFixedHeight ( 80 );

        auto * container = new QWidget;
        auto * layout    = new QVBoxLayout ( container );
        layout -> setContentsMargins ( 2 , 2 , 2 , 2 );
        layout -> setSpacing ( 2 );
        layout -> setAlignment ( Qt::AlignTop );

        area -> setWidget ( container );
        return { area , layout };
    }

void
    CICer::addTip ( QLineEdit * edit , QLayout * layout )
    {
        const QString content = edit -> text ( ) . trimmed ( );
        if ( content . isEmpty ( ) )
            {
                return;
            }

        // 同样的内容已经显示过就不再添加
        for ( int i = 0 ; i < layout -> count ( ) ; ++ i )
            {
                QLayoutItem * item = layout -> itemAt ( i );
                QWidget *     row  = item -> widget ( );
                if ( row == nullptr )
                    {
                        continue;
                    }
                auto * label = row -> findChild < QLabel * > ( );
                if ( label != nullptr && label -> text ( ) == content )
                    {
                        return;
                    }
            }

        auto * row       = new QWidget;
        auto * rowLayout = new QHBoxLayout ( row );
        rowLayout -> setContentsMargins ( 4 , 0 , 2 , 0 );
        rowLayout -> setSpacing ( 4 );

        auto * label  = new QLabel ( content );
        auto * remove = new QPushButton ( "×" );
        remove -> setFixedSize ( 20 , 20 );

        rowLayout -> addWidget ( label );
        rowLayout -> addStretch ( 1 );
        rowLayout -> addWidget ( remove );
        layout -> addWidget ( row );

        connect
            (
             remove ,
             & QPushButton::clicked ,
             this ,
             [layout, row]
                 {
                     layout -> removeWidget ( row );
                     row -> deleteLater ( );
                 }
            );

        edit -> clear ( );
    }

// 读取展示区里所有条目的文本
static QStringList
    collectTips ( QLayout * layout )
    {
        QStringList texts;
        for ( int i = 0 ; i < layout -> count ( ) ; ++ i )
            {
                QLayoutItem * item = layout -> itemAt ( i );
                QWidget *     row  = item -> widget ( );
                if ( row == nullptr )
                    {
                        continue;
                    }
                auto * label = row -> findChild < QLabel * > ( );
                if ( label != nullptr )
                    {
                        texts << label -> text ( );
                    }
            }
        return texts;
    }

void
    CICer::ensure ( )
    {
        const QString name   = nameEdit -> text ( ) . trimmed ( );
        const QString gender = genderEdit -> text ( ) . trimmed ( );

        QStringList   numbers = collectTips ( numberDisplayLayout );
        const QString number  = numberEdit -> text ( ) . trimmed ( );
        if ( ! number . isEmpty ( ) && ! numbers . contains ( number ) )
            {
                numbers << number;
            }

        QStringList   addresses = collectTips ( addressDisplayLayout );
        const QString address   = addressEdit -> text ( ) . trimmed ( );
        if ( ! address . isEmpty ( ) && ! addresses . contains ( address ) )
            {
                addresses << address;
            }

        QStringList   emails = collectTips ( emailDisplayLayout );
        const QString email  = emailEdit -> text ( ) . trimmed ( );
        if ( ! email . isEmpty ( ) && ! emails . contains ( email ) )
            {
                emails << email;
            }

        if ( name . isEmpty ( ) )
            {
                QMessageBox::warning ( this , tr ( "提示" ) , tr ( "联系人必须有姓名" ) );
                return;
            }
        if ( numbers . isEmpty ( ) )
            {
                QMessageBox::warning ( this , tr ( "提示" ) , tr ( "联系人至少需要一个电话号码" ) );
                return;
            }

        name_      = name;
        gender_    = gender;
        numbers_   = numbers;
        addresses_ = addresses;
        emails_    = emails;

        // save info

        accept ( );
    }

QString
    CICer::nameText ( ) const
    {
        return name_;
    }

QString
    CICer::genderText ( ) const
    {
        return gender_;
    }

QStringList
    CICer::numberTexts ( ) const
    {
        return numbers_;
    }

QStringList
    CICer::addressTexts ( ) const
    {
        return addresses_;
    }

QStringList
    CICer::emailTexts ( ) const
    {
        return emails_;
    }

CICer::CICer ( QWidget * parent , const char * title )
    :
    ContactInfoController ( QRect ( 0 , 0 , 400 , 600 ) , parent , title )
    {
        auto * nameBox    = new QGroupBox;
        auto * genderBox  = new QGroupBox;
        auto * numberBox  = new QGroupBox;
        auto * addressBox = new QGroupBox;
        auto * emailBox   = new QGroupBox;

        auto * mainLayout  = new QVBoxLayout;
        auto * nameArea    = new QVBoxLayout;
        auto * genderArea  = new QVBoxLayout;
        auto * numberArea  = new QVBoxLayout;
        auto * addressArea = new QVBoxLayout;
        auto * emailArea   = new QVBoxLayout;
        auto * ensureArea  = new QHBoxLayout;

        nameEdit    = new QLineEdit;
        genderEdit  = new QLineEdit;
        numberEdit  = new QLineEdit;
        addressEdit = new QLineEdit;
        emailEdit   = new QLineEdit;

        auto * genderChooser  = new QComboBox;
        auto * numberEnsurer  = new QPushButton;
        auto * addressEnsurer = new QPushButton;
        auto * emailEnsurer   = new QPushButton;

        auto [ numberDisplayer , numberLayout ]   = makeDisplayArea ( );
        auto [ addressDisplayer , addressLayout ] = makeDisplayArea ( );
        auto [ emailDisplayer , emailLayout ]     = makeDisplayArea ( );
        numberDisplayLayout                       = numberLayout;
        addressDisplayLayout                      = addressLayout;
        emailDisplayLayout                        = emailLayout;

        auto * ensureButton = new QPushButton;
        auto * cancelButton = new QPushButton;

        this -> setLayout ( mainLayout );
        mainLayout -> addWidget ( nameBox );
        mainLayout -> addWidget ( genderBox );
        mainLayout -> addWidget ( numberBox );
        mainLayout -> addWidget ( addressBox );
        mainLayout -> addWidget ( emailBox );
        nameBox -> setTitle ( tr ( "姓名" ) );
        genderBox -> setTitle ( tr ( "性别" ) );
        numberBox -> setTitle ( tr ( "电话号码" ) );
        addressBox -> setTitle ( tr ( "地址" ) );
        emailBox -> setTitle ( tr ( "邮箱地址" ) );
        nameBox -> setLayout ( nameArea );
        genderBox -> setLayout ( genderArea );
        numberBox -> setLayout ( numberArea );
        addressBox -> setLayout ( addressArea );
        emailBox -> setLayout ( emailArea );
        mainLayout -> addLayout ( ensureArea );

        nameArea -> addWidget ( nameEdit );

        auto * genderDiv1 = new QHBoxLayout;
        genderArea -> addLayout ( genderDiv1 );
        genderDiv1 -> addWidget ( genderEdit );
        genderDiv1 -> addWidget ( genderChooser );
        genderEdit -> setText ( tr ( "男" ) );
        genderChooser -> addItems ( { tr ( "男" ) , tr ( "女" ) } );
        connect
            (
             genderChooser ,
             & QComboBox::currentTextChanged ,
             this ,
             [this, genderChooser]
                 {
                     genderEdit -> setText ( genderChooser -> currentText ( ) );
                 }
            );

        auto * numberDiv1 = new QHBoxLayout;
        numberArea -> addLayout ( numberDiv1 );
        numberDiv1 -> addWidget ( numberEdit );
        numberDiv1 -> addWidget ( numberEnsurer );
        numberArea -> addWidget ( numberDisplayer );
        connect
            (
             numberEdit ,
             & QLineEdit::returnPressed ,
             this ,
             [this]
                 {
                     addTip ( numberEdit , numberDisplayLayout );
                 }
            );
        connect
            (
             numberEnsurer ,
             & QPushButton::clicked ,
             this ,
             [this]
                 {
                     addTip ( numberEdit , numberDisplayLayout );
                 }
            );

        auto * addressDiv1 = new QHBoxLayout;
        addressArea -> addLayout ( addressDiv1 );
        addressDiv1 -> addWidget ( addressEdit );
        addressDiv1 -> addWidget ( addressEnsurer );
        addressArea -> addWidget ( addressDisplayer );
        connect
            (
             addressEdit ,
             & QLineEdit::returnPressed ,
             this ,
             [this]
                 {
                     addTip ( addressEdit , addressDisplayLayout );
                 }
            );
        connect
            (
             addressEnsurer ,
             & QPushButton::clicked ,
             this ,
             [this]
                 {
                     addTip ( addressEdit , addressDisplayLayout );
                 }
            );

        auto * emailDiv1 = new QHBoxLayout;
        emailArea -> addLayout ( emailDiv1 );
        emailDiv1 -> addWidget ( emailEdit );
        emailDiv1 -> addWidget ( emailEnsurer );
        emailArea -> addWidget ( emailDisplayer );
        connect
            (
             emailEdit ,
             & QLineEdit::returnPressed ,
             this ,
             [this]
                 {
                     addTip ( emailEdit , emailDisplayLayout );
                 }
            );
        connect
            (
             emailEnsurer ,
             & QPushButton::clicked ,
             this ,
             [this]
                 {
                     addTip ( emailEdit , emailDisplayLayout );
                 }
            );

        ensureArea -> addWidget ( ensureButton );
        ensureArea -> addWidget ( cancelButton );
        ensureButton -> setText ( tr ( "确定" ) );
        cancelButton -> setText ( tr ( "取消" ) );
        connect
            (
             ensureButton ,
             & QPushButton::clicked ,
             this ,
             & CICer::ensure
            );
        connect ( cancelButton , & QPushButton::clicked , this , & QDialog::reject );
    }
