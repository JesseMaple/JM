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

        private:
            QRect usedRect;

            QWidget *     centralWidget;
            QGridLayout * contactGrid;

            const char * skyCard = R"(
    border: 1px solid #56F7F0;
    border-radius: 10px;
    background: #ffffff;
    padding: 1px 10px;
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
                refreshContactsDisplayArea ( const QString & info );

            void
                addContact ( );

            void
                deleteContact ( );

            void
                updateContact ( );
    };


#endif //CONCK_CPP_GUI_QT_MAINWINDOW_H
