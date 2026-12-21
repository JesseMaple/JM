#include "StringTool.h"

std::string StringTool::trim( const std::string& s ) {
    auto begin = s.find_first_not_of ( whitespace );
    if ( begin == std::string::npos ) return "";
    auto end = s.find_last_not_of ( whitespace );
    return s.substr ( begin , end - begin + 1 );
}

std::string StringTool::ltrim ( const std::string& s ) {
    auto begin = s.find_first_not_of ( whitespace );
    if ( begin == std::string::npos ) return "";
    return s.substr ( begin );
}

std::string StringTool::rtrim ( const std::string& s ) {
    auto end = s.find_last_not_of ( whitespace );
    if ( end == std::string::npos ) return "";
    return s.substr ( 0 , end + 1 );
}

void StringTool::trim ( std::string& s ) {
    auto first = s.find_first_not_of ( whitespace );

    // 全是空白（或空串）
    if ( first == std::string::npos ) {
        s.clear ( );
        return;
    }

    auto last = s.find_last_not_of ( whitespace );

    // 先删右边，再删左边
    s.erase ( last + 1 );          // 删除 [last+1, 末尾)
    s.erase ( 0 , first );         // 删除 [0, first)
}

void StringTool::ltrim ( std::string& s ) {
    auto first = s.find_first_not_of ( whitespace );

    if ( first == std::string::npos ) {
        s.clear ( );
        return;
    }

    s.erase ( 0 , first );
}

void StringTool::rtrim ( std::string& s ) {
    auto last = s.find_last_not_of ( whitespace );

    if ( last == std::string::npos ) {
        s.clear ( );
        return;
    }

    s.erase ( last + 1 );
}