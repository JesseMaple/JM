//
// Created by JokerChau on 2026/12/16.
//

#include "CICer.h"
#include <QGroupBox>
#include <QVBoxLayout>
#include <QHBoxLayout>
#include <QWidget>
#include <QEvent>
#include <QTimer>
#include <QLineEdit>
#include <QComboBox>
#include <QPushButton>
#include <QLabel>
#include <QLayout>
#include <QMessageBox>
#include <QStringList>
#include <utility>
#include <QLayoutItem>
#include "MainWindow.h"
#include <cstddef>
#include "ContactEventHandler.h"

// 展示区：滚动区 + 内部容器 + 垂直布局，与 Python 版结构一致
static std::pair < QScrollArea * , QVBoxLayout * >
    makeDisplayArea ( )
    {
        auto * area = new QScrollArea;
        area -> setWidgetResizable ( true );
        area -> setFixedHeight ( 80 );
        area -> setFocusPolicy ( Qt::NoFocus );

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
        const QString name       = nameEdit -> text ( ) . trimmed ( );
        const QString genderText = genderEdit -> text ( ) . trimmed ( );
        const QString gender     = genderText == tr ( "未设置" ) ? QString ( ) : genderText;
        const bool    careGender = gender != "";
        const bool    male       = gender == tr ( "男" );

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

        QStringList   groups = collectTips ( groupDisplayLayout );
        const QString group  = groupEdit -> text ( ) . trimmed ( );
        if ( ! group . isEmpty ( ) && ! groups . contains ( group ) )
            {
                groups << group;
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
        groups_    = groups;

        QString             filepath = "contact.db";
        ContactEventHandler hdl ( filepath );
        Contact             contact;
        contact . id        = editingId;
        contact . name      = name_;
        contact . gender    = gender_;
        contact . numbers   = numbers_;
        contact . addresses = addresses_;
        contact . emails    = emails_;
        contact . groups    = groups_;

        const bool ok = editingId != 0 ?
                            hdl . updateContact ( contact ) :
                            hdl . saveContact ( contact );
        if ( ! ok )
            {
                QMessageBox::warning
                    (
                     this ,
                     tr ( "提示" ) ,
                     editingId != 0 ? tr ( "修改失败" ) : tr ( "保存失败" )
                    );
                return;
            }

        accept ( );
    }

void
    CICer::setTabOrders ( std::vector < QWidget * > & widgets )
    {
        for ( std::size_t i = 1 ; i < widgets . size ( ) ; i ++ )
            {
                setTabOrder ( widgets [ i - 1 ] , widgets [ i ] );
            }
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

QStringList
    CICer::groupTexts ( ) const
    {
        return groups_;
    }

void
    CICer::loadContact ( const Contact & contact )
    {
        editingId = contact . id;

        nameEdit -> setText ( contact . name );
        if ( contact . gender . isEmpty ( ) )
            {
                genderChooser -> setCurrentText ( tr ( "未设置" ) );
            }
        else
            {
                genderChooser -> setCurrentText ( contact . gender );
            }
        genderEdit -> setText ( genderChooser -> currentText ( ) );

        auto fillTips = [ this ] ( const QStringList & values , QLineEdit * edit , QLayout * layout )
            {
                for ( const QString & value : values )
                    {
                        edit -> setText ( value );
                        addTip ( edit , layout );
                    }
            };

        fillTips ( contact . numbers , numberEdit , numberDisplayLayout );
        fillTips ( contact . addresses , addressEdit , addressDisplayLayout );
        fillTips ( contact . emails , emailEdit , emailDisplayLayout );
        fillTips ( contact . groups , groupEdit , groupDisplayLayout );
    }

CICer::CICer ( QWidget * parent , const char * title )
    :
    ContactInfoController ( QRect ( 0 , 0 , 400 , 600 ) , parent , title )
    {
        MainWindow::ShadowMaker shadowMaker;

        auto * nameBox    = new QGroupBox;
        auto * genderBox  = new QGroupBox;
        auto * numberBox  = new QGroupBox;
        auto * addressBox = new QGroupBox;
        auto * emailBox   = new QGroupBox;
        auto * groupBox   = new QGroupBox;

        auto * content     = new QWidget;
        auto * mainLayout  = new QVBoxLayout ( content );
        auto * nameArea    = new QVBoxLayout;
        auto * genderArea  = new QVBoxLayout;
        auto * numberArea  = new QVBoxLayout;
        auto * addressArea = new QVBoxLayout;
        auto * emailArea   = new QVBoxLayout;
        auto * groupArea   = new QVBoxLayout;
        auto * ensureArea  = new QHBoxLayout;

        nameEdit    = new QLineEdit;
        genderEdit  = new QLineEdit;
        numberEdit  = new QLineEdit;
        addressEdit = new QLineEdit;
        emailEdit   = new QLineEdit;
        groupEdit   = new QLineEdit;

        genderChooser         = new QComboBox;
        auto * numberEnsurer  = new QPushButton;
        auto * addressEnsurer = new QPushButton;
        auto * emailEnsurer   = new QPushButton;
        auto * groupEnsurer   = new QPushButton;

        auto [ numberDisplayer , numberLayout ]   = makeDisplayArea ( );
        auto [ addressDisplayer , addressLayout ] = makeDisplayArea ( );
        auto [ emailDisplayer , emailLayout ]     = makeDisplayArea ( );
        auto [ groupDisplayer , groupLayout ]     = makeDisplayArea ( );
        numberDisplayLayout                       = numberLayout;
        addressDisplayLayout                      = addressLayout;
        emailDisplayLayout                        = emailLayout;
        groupDisplayLayout                        = groupLayout;

        auto * ensureButton = new QPushButton;
        auto * cancelButton = new QPushButton;

        scrollArea = new QScrollArea;
        scrollArea -> setWidgetResizable ( true );
        scrollArea -> setWidget ( content );
        scrollArea -> setFocusPolicy ( Qt::NoFocus );
        auto * dialogLayout = new QVBoxLayout ( this );
        dialogLayout -> addWidget ( scrollArea );

        mainLayout -> addWidget ( nameBox );
        mainLayout -> addWidget ( genderBox );
        mainLayout -> addWidget ( numberBox );
        mainLayout -> addWidget ( addressBox );
        mainLayout -> addWidget ( emailBox );
        mainLayout -> addWidget ( groupBox );
        nameBox -> setTitle ( tr ( "姓名" ) );
        genderBox -> setTitle ( tr ( "性别" ) );
        numberBox -> setTitle ( tr ( "电话号码" ) );
        addressBox -> setTitle ( tr ( "地址" ) );
        emailBox -> setTitle ( tr ( "邮箱地址" ) );
        groupBox -> setTitle ( tr ( "分组" ) );
        nameBox -> setLayout ( nameArea );
        genderBox -> setLayout ( genderArea );
        numberBox -> setLayout ( numberArea );
        addressBox -> setLayout ( addressArea );
        emailBox -> setLayout ( emailArea );
        groupBox -> setLayout ( groupArea );
        mainLayout -> addStretch ( 1 );
        dialogLayout -> addLayout ( ensureArea );

        nameArea -> addWidget ( nameEdit );
        nameEdit -> setPlaceholderText ( tr ( "请输入姓名" ) );

        auto * genderDiv1 = new QHBoxLayout;
        genderArea -> addLayout ( genderDiv1 );
        genderDiv1 -> addWidget ( genderEdit );
        genderDiv1 -> addWidget ( genderChooser );
        genderEdit -> setText ( tr ( "男" ) );
        genderEdit -> setReadOnly ( true );
        genderEdit -> setFocusPolicy ( Qt::NoFocus );
        genderChooser -> addItems ( { tr ( "男" ) , tr ( "女" ) , tr ( "未设置" ) } );
        connect
            (
             genderChooser ,
             & QComboBox::currentTextChanged ,
             this ,
             [this]
                 {
                     genderEdit -> setText ( genderChooser -> currentText ( ) );
                 }
            );

        auto * numberDiv1 = new QHBoxLayout;
        numberArea -> addLayout ( numberDiv1 );
        numberDiv1 -> addWidget ( numberEdit );
        numberDiv1 -> addWidget ( numberEnsurer );
        numberEdit -> setPlaceholderText ( tr ( "请输入电话号码……" ) );
        numberEnsurer -> setText ( tr ( "确认" ) );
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
        addressEdit -> setPlaceholderText ( tr ( "请输入地址……" ) );
        addressEnsurer -> setText ( tr ( "确认" ) );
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
        emailEdit -> setPlaceholderText ( tr ( "请输入邮箱……" ) );
        emailEnsurer -> setText ( tr ( "确认" ) );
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

        auto * groupDiv1 = new QHBoxLayout;
        groupArea -> addLayout ( groupDiv1 );
        groupDiv1 -> addWidget ( groupEdit );
        groupDiv1 -> addWidget ( groupEnsurer );
        auto * groupDiv2 = new QHBoxLayout;
        groupArea -> addLayout ( groupDiv2 );
        auto * familyBtn = new QPushButton;
        familyBtn -> setText ( tr ( "家人" ) );
        auto * friendBtn = new QPushButton;
        friendBtn -> setText ( tr ( "朋友" ) );
        auto * teacherBtn = new QPushButton;
        teacherBtn -> setText ( tr ( "老师" ) );
        auto * colleagueBtn = new QPushButton;
        colleagueBtn -> setText ( tr ( "同事" ) );
        auto * supervisorBtn = new QPushButton;
        supervisorBtn -> setText ( tr ( "上司" ) );
        groupDiv2 -> addWidget ( familyBtn );
        groupDiv2 -> addWidget ( friendBtn );
        groupDiv2 -> addWidget ( teacherBtn );
        groupDiv2 -> addWidget ( colleagueBtn );
        groupDiv2 -> addWidget ( supervisorBtn );
        groupEdit -> setPlaceholderText ( tr ( "请输入分组……" ) );
        groupEnsurer -> setText ( tr ( "确认" ) );
        groupArea -> addWidget ( groupDisplayer );
        connect
            (
             familyBtn ,
             & QPushButton::clicked ,
             this ,
             [this]
                 {
                     groupEdit -> setText ( tr ( "家人" ) );
                 }
            );
        connect
            (
             friendBtn ,
             & QPushButton::clicked ,
             this ,
             [this]
                 {
                     groupEdit -> setText ( tr ( "朋友" ) );
                 }
            );
        connect
            (
             teacherBtn ,
             & QPushButton::clicked ,
             this ,
             [this]
                 {
                     groupEdit -> setText ( tr ( "老师" ) );
                 }
            );
        connect
            (
             colleagueBtn ,
             & QPushButton::clicked ,
             this ,
             [this]
                 {
                     groupEdit -> setText ( tr ( "同事" ) );
                 }
            );
        connect
            (
             supervisorBtn ,
             & QPushButton::clicked ,
             this ,
             [this]
                 {
                     groupEdit -> setText ( tr ( "上司" ) );
                 }
            );
        connect
            (
             groupEdit ,
             & QLineEdit::returnPressed ,
             this ,
             [this]
                 {
                     addTip ( groupEdit , groupDisplayLayout );
                 }
            );
        connect
            (
             groupEnsurer ,
             & QPushButton::clicked ,
             this ,
             [this]
                 {
                     addTip ( groupEdit , groupDisplayLayout );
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

        for ( auto * b : {
                  numberEnsurer ,
                  addressEnsurer ,
                  emailEnsurer ,
                  groupEnsurer ,
                  familyBtn ,
                  friendBtn ,
                  teacherBtn ,
                  colleagueBtn ,
                  supervisorBtn ,
                  ensureButton ,
                  cancelButton ,
              } )
            {
                b -> setAutoDefault ( false );
                b -> setDefault ( false );
            }

        nameEdit -> setGraphicsEffect ( shadowMaker ( ) );
        nameEdit -> setStyleSheet ( CICerStyle );
        genderEdit -> setGraphicsEffect ( shadowMaker ( ) );
        genderEdit -> setStyleSheet ( CICerStyle );
        genderChooser -> setGraphicsEffect ( shadowMaker ( ) );
        genderChooser -> setStyleSheet ( CICerStyle );
        numberEdit -> setGraphicsEffect ( shadowMaker ( ) );
        numberEdit -> setStyleSheet ( CICerStyle );
        numberEnsurer -> setGraphicsEffect ( shadowMaker ( ) );
        numberEnsurer -> setStyleSheet ( CICerStyle );
        auto * tempNumberContainer = numberDisplayer -> findChild < QWidget * > ( );
        tempNumberContainer -> setStyleSheet ( CICerStyle );
        tempNumberContainer -> setGraphicsEffect ( shadowMaker ( ) );
        addressEdit -> setGraphicsEffect ( shadowMaker ( ) );
        addressEdit -> setStyleSheet ( CICerStyle );
        addressEnsurer -> setGraphicsEffect ( shadowMaker ( ) );
        addressEnsurer -> setStyleSheet ( CICerStyle );
        auto * tempAddressContainer = addressDisplayer -> findChild < QWidget * > ( );
        tempAddressContainer -> setStyleSheet ( CICerStyle );
        tempAddressContainer -> setGraphicsEffect ( shadowMaker ( ) );
        emailEdit -> setGraphicsEffect ( shadowMaker ( ) );
        emailEdit -> setStyleSheet ( CICerStyle );
        emailEnsurer -> setGraphicsEffect ( shadowMaker ( ) );
        emailEnsurer -> setStyleSheet ( CICerStyle );
        auto * tempEmailContainer = emailDisplayer -> findChild < QWidget * > ( );
        tempEmailContainer -> setStyleSheet ( CICerStyle );
        tempEmailContainer -> setGraphicsEffect ( shadowMaker ( ) );
        groupEdit -> setGraphicsEffect ( shadowMaker ( ) );
        groupEdit -> setStyleSheet ( CICerStyle );
        groupEnsurer -> setGraphicsEffect ( shadowMaker ( ) );
        groupEnsurer -> setStyleSheet ( CICerStyle );
        auto * tempGroupContainer = groupDisplayer -> findChild < QWidget * > ( );
        tempGroupContainer -> setStyleSheet ( CICerStyle );
        tempGroupContainer -> setGraphicsEffect ( shadowMaker ( ) );

        std::vector < QWidget * > widgets = {
                nameEdit ,
                genderChooser ,
                numberEdit ,
                numberEnsurer ,
                addressEdit ,
                addressEnsurer ,
                emailEdit ,
                emailEnsurer ,
                groupEdit ,
                groupEnsurer ,
                familyBtn ,
                friendBtn ,
                teacherBtn ,
                colleagueBtn ,
                supervisorBtn ,
                ensureButton ,
                cancelButton ,
                nameEdit
            };
        setTabOrders ( widgets );
        nameEdit -> installEventFilter ( this );
        nameEdit -> setFocus ( );
    }

// CICer.cpp
void
    CICer::showEvent ( QShowEvent * event )
    {
        QDialog::showEvent ( event );   // 先让基类做它该做的
        nameEdit -> setFocus ( );
        scrollArea -> ensureWidgetVisible ( nameEdit );
    }

bool
    CICer::eventFilter ( QObject * watched , QEvent * event )
    {
        if ( watched == nameEdit && event -> type ( ) == QEvent::FocusIn )
            {
                // 等焦点切换完成、布局稳定后再滚动到可见位置
                QTimer::singleShot
                    (
                     0 ,
                     this ,
                     [this]
                         {
                             if ( scrollArea != nullptr )
                                 {
                                     scrollArea -> ensureWidgetVisible ( nameEdit , 0 , 20 );
                                 }
                         }
                    );
            }
        return QDialog::eventFilter ( watched , event );
    }
