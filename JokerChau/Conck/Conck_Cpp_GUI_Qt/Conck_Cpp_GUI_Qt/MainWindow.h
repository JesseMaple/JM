//
// Created by JokerChau on 2026/12/13.
//

#ifndef CONCK_CPP_GUI_QT_MAINWINDOW_H
#define CONCK_CPP_GUI_QT_MAINWINDOW_H

#include <QMainWindow>
#include <QRect>
#include <QWidget>
#include <QBoxLayout>
#include <QString>
#include <QGraphicsDropShadowEffect>
#include <QFont>

class ContactDisplayCard;
class QScrollArea;
class QResizeEvent;

class MainWindow : public QMainWindow
    {
            Q_OBJECT

        public:
            inline static QRect rectNoTaskbar;

            explicit
                MainWindow ( QWidget * parent = nullptr );

            static QRect
                computeRectNeeded ( int w , int h , int divisor );

            static void
                setRectNeeded ( int w , int h , int divisor = 2 , QWidget * widget = nullptr );

            using ShadowMaker = decltype([]
                {
                    auto * fx = new QGraphicsDropShadowEffect;
                    fx -> setBlurRadius ( 24 );
                    fx -> setOffset ( 0 , 4 );
                    fx -> setColor ( QColor ( 0 , 0 , 0 , 70 ) );
                    return fx;
                }); // ShadowMaker 就是这个 lambda 表达式的类型

        protected:
            void
                resizeEvent ( QResizeEvent * event ) override;

        private:
            QRect usedRect;

            QWidget *            centralWidget;
            QGridLayout *        contactGrid;
            QScrollArea *        contactScroll = nullptr;
            ContactDisplayCard * selectedCard = nullptr;

            const char * skyCard = R"(
    border: 1px solid #56F7F0;
    border-radius: 10px;
    background: #ffffff;
    padding: 1px 10px;
    )";

            const char * orangeCard = R"(
    QWidget#contactDisplayCard {
        border: 1px solid #FF9800;
        border-radius: 10px;
        background: #FFF4E5;
        padding: 1px 10px;
    }
    )";

            void
                setRectNeeded ( );

            void
                setTopArea ( QBoxLayout * layout , int stretchFactor );

            void
                setMidArea ( QBoxLayout * layout , int stretchFactor );

            void
                setBottomArea ( QBoxLayout * layout , int stretchFactor );

            void
                refreshContactsDisplayArea ( const QString & info = "" );

            void
                updateCardSizes ( );

            void
                onContactCardClicked ( ContactDisplayCard * card );

            void
                addContact ( );

            void
                deleteContact ( );

            void
                updateContact ( );
    };


#endif //CONCK_CPP_GUI_QT_MAINWINDOW_H
