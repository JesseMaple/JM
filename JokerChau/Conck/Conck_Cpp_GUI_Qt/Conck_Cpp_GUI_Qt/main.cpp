#include "MainWindow.h"
#include <QApplication>

int
main(int argc, char *argv[])
    {
        auto app = QApplication(argc, argv);
        MainWindow window;
        window.show();
        return QApplication::exec();
    }
