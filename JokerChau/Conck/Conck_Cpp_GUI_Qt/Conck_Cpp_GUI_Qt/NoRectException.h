//
// Created by JokerChau on 2026/12/15.
//

#ifndef CONCK_CPP_GUI_QT_NORECTEXCEPTION_H
#define CONCK_CPP_GUI_QT_NORECTEXCEPTION_H
#include <stdexcept>
#include <string>


class NoRectException : public std::runtime_error
    {
        public:
            explicit
                NoRectException ( const std::string & msg )
                :
                std::runtime_error ( msg ) { };
    };


#endif //CONCK_CPP_GUI_QT_NORECTEXCEPTION_H
