//
// Created by JokerChau on 2026/12/18.
//

#include "ContactDisplayCard.h"

#include <QLabel>
#include <QLayout>
#include <QMouseEvent>
#include <QPushButton>
#include <QSizePolicy>
#include <QStyle>
#include <QVBoxLayout>

namespace
    {
        // 流式布局：从左到右排，排满一行自动换行；Qt 没有自带的流式布局
        class FlowLayout : public QLayout
            {
                public:
                    explicit
                        FlowLayout
                        (
                            QWidget * parent   = nullptr ,
                            int       hSpacing = - 1 ,
                            int       vSpacing = - 1
                            )
                        :
                        QLayout ( parent )
                       ,
                        m_hSpace ( hSpacing )
                       ,
                        m_vSpace ( vSpacing ) { }

                    ~ FlowLayout ( ) override
                        {
                            while ( QLayoutItem * item = takeAt ( 0 ) )
                                {
                                    delete item;
                                }
                        }

                    void
                        addItem ( QLayoutItem * item ) override
                        {
                            itemList . append ( item );
                        }

                    int
                        count ( ) const override
                        {
                            return itemList . size ( );
                        }

                    QLayoutItem *
                    itemAt ( int index ) const override
                        {
                            return itemList . value ( index );
                        }

                    QLayoutItem *
                    takeAt ( int index ) override
                        {
                            if ( index >= 0 && index < itemList . size ( ) )
                                {
                                    return itemList . takeAt ( index );
                                }
                            return nullptr;
                        }

                    Qt::Orientations
                        expandingDirections ( ) const override
                        {
                            return Qt::Orientations ( );
                        }

                    bool
                        hasHeightForWidth ( ) const override
                        {
                            return true;
                        }

                    int
                        heightForWidth ( int width ) const override
                        {
                            return doLayout ( QRect ( 0 , 0 , width , 0 ) , true );
                        }

                    void
                        setGeometry ( const QRect & rect ) override
                        {
                            QLayout::setGeometry ( rect );
                            doLayout ( rect , false );
                        }

                    QSize
                        sizeHint ( ) const override
                        {
                            return minimumSize ( );
                        }

                    QSize
                        minimumSize ( ) const override
                        {
                            QSize size;
                            for ( const QLayoutItem * item : itemList )
                                {
                                    size = size . expandedTo ( item -> minimumSize ( ) );
                                }
                            const QMargins margins = contentsMargins ( );
                            size                   += QSize
                                (
                                 margins . left ( ) + margins . right ( ) ,
                                 margins . top ( ) + margins . bottom ( )
                                );
                            return size;
                        }

                private:
                    int
                        doLayout ( const QRect & rect , bool testOnly ) const
                        {
                            int left , top , right , bottom;
                            getContentsMargins ( & left , & top , & right , & bottom );
                            const QRect effectiveRect = rect . adjusted ( + left , + top , - right , - bottom );
                            int         x             = effectiveRect . x ( );
                            int         y             = effectiveRect . y ( );
                            int         lineHeight    = 0;

                            for ( QLayoutItem * item : itemList )
                                {
                                    QWidget * widget = item -> widget ( );
                                    int       spaceX = m_hSpace;
                                    if ( spaceX == - 1 && widget )
                                        {
                                            spaceX = widget -> style ( ) -> layoutSpacing
                                                (
                                                 QSizePolicy::PushButton ,
                                                 QSizePolicy::PushButton ,
                                                 Qt::Horizontal
                                                );
                                        }
                                    int spaceY = m_vSpace;
                                    if ( spaceY == - 1 && widget )
                                        {
                                            spaceY = widget -> style ( ) -> layoutSpacing
                                                (
                                                 QSizePolicy::PushButton ,
                                                 QSizePolicy::PushButton ,
                                                 Qt::Vertical
                                                );
                                        }

                                    int nextX = x + item -> sizeHint ( ) . width ( ) + spaceX;
                                    // 这一行放不下了，且本行已经有东西，就换行
                                    if ( nextX - spaceX > effectiveRect . right ( ) + 1 && lineHeight > 0 )
                                        {
                                            x          = effectiveRect . x ( );
                                            y          = y + lineHeight + spaceY;
                                            nextX      = x + item -> sizeHint ( ) . width ( ) + spaceX;
                                            lineHeight = 0;
                                        }

                                    if ( ! testOnly )
                                        {
                                            item -> setGeometry
                                                ( QRect ( QPoint ( x , y ) , item -> sizeHint ( ) ) );
                                        }
                                    x          = nextX;
                                    lineHeight = qMax ( lineHeight , item -> sizeHint ( ) . height ( ) );
                                }
                            return y + lineHeight - rect . y ( ) + bottom;
                        }

                    QList < QLayoutItem * > itemList;
                    int                     m_hSpace;
                    int                     m_vSpace;
            };
    }

ContactDisplayCard::ContactDisplayCard ( const Contact & contact , QWidget * parent )
    :
    QWidget ( parent )
   ,
    id ( contact . id )
    {
        setObjectName ( "contactDisplayCard" );
        setAttribute ( Qt::WA_StyledBackground , true );
        setCursor ( Qt::PointingHandCursor );
        normalStyleSheet =
            QStringLiteral
            (
             "QWidget#contactDisplayCard {"
             " background: #ffffff;"
             " border: 1px solid #56F7F0;"
             " border-radius: 10px;"
             " padding: 1px 10px;"
             " }"
            );
        setStyleSheet ( normalStyleSheet );

        auto * mainLayout = new QVBoxLayout ( this );
        mainLayout -> setContentsMargins ( 12 , 10 , 12 , 10 );
        mainLayout -> setSpacing ( 4 );

        // 姓名、性别：各一行
        auto * nameLabel = new QLabel ( QStringLiteral ( "姓名：" ) + contact . name , this );
        nameLabel -> setWordWrap ( true );
        mainLayout -> addWidget ( nameLabel );

        const QString genderText = contact . gender . isEmpty ( ) ?
                                       QStringLiteral ( "未填写" ) :
                                       contact . gender;
        auto * genderLabel = new QLabel ( QStringLiteral ( "性别：" ) + genderText , this );
        mainLayout -> addWidget ( genderLabel );

        // 电话、地址、邮箱：纵向，每次一个值
        auto addSection = [ this , mainLayout ] ( const QString & title , const QStringList & values )
            {
                if ( values . isEmpty ( ) )
                    {
                        return;
                    }
                mainLayout -> addWidget ( new QLabel ( title + QStringLiteral ( "：" ) , this ) );
                for ( const QString & value : values )
                    {
                        auto * line = new QLabel ( value , this );
                        line -> setWordWrap ( true );
                        mainLayout -> addWidget ( line );
                    }
            };

        addSection ( QStringLiteral ( "电话" ) , contact . numbers );
        addSection ( QStringLiteral ( "地址" ) , contact . addresses );
        addSection ( QStringLiteral ( "邮箱" ) , contact . emails );

        // 分组：一行放满自动换行，每项是不连接任何槽的 QPushButton
        if ( ! contact . groups . isEmpty ( ) )
            {
                mainLayout -> addWidget ( new QLabel ( QStringLiteral ( "分组：" ) , this ) );
                auto * groupContainer = new QWidget ( this );
                auto * flow           = new FlowLayout ( groupContainer , 4 , 4 );
                for ( const QString & group : contact . groups )
                    {
                        auto * button = new QPushButton ( group , groupContainer );
                        button -> setAutoDefault ( false );
                        flow -> addWidget ( button );
                    }
                mainLayout -> addWidget ( groupContainer );
            }

        mainLayout -> addStretch ( 1 );
    }

qlonglong
    ContactDisplayCard::contactId ( ) const
    {
        return id;
    }

bool
    ContactDisplayCard::isSelected ( ) const
    {
        return selected;
    }

void
    ContactDisplayCard::setSelectedStyleSheet ( const QString & styleSheet )
    {
        selectedStyleSheet = styleSheet;
        if ( selected )
            {
                setStyleSheet ( selectedStyleSheet );
            }
    }

void
    ContactDisplayCard::setSelected ( bool selected )
    {
        if ( this -> selected == selected )
            {
                return;
            }
        this -> selected = selected;
        setStyleSheet
            (
             selected ?
                 selectedStyleSheet :
                 normalStyleSheet
            );
    }

void
    ContactDisplayCard::mousePressEvent ( QMouseEvent * event )
    {
        if ( event -> button ( ) == Qt::LeftButton )
            {
                emit clicked ( id );
            }
        QWidget::mousePressEvent ( event );
    }
