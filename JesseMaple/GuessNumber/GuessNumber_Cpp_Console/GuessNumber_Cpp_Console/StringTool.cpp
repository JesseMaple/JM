#include "StringTool.h"

std::string StringTool::trim ( const std::string& s ) {
	return StringTool::trim ( s , whitespace );
}

std::string StringTool::trim ( const std::string& s , const std::string& match ) {
	auto begin = s.find_first_not_of ( match );
	if ( begin == std::string::npos ) return "";
	auto end = s.find_last_not_of ( match );
	return s.substr ( begin , end - begin + 1 );
}

std::string StringTool::ltrim ( const std::string& s ) {
	return ltrim ( s , whitespace );
}

std::string StringTool::ltrim ( const std::string& s , const std::string& match ) {
	auto begin = s.find_first_not_of ( match );
	if ( begin == std::string::npos ) return "";
	return s.substr ( begin );
}

std::string StringTool::rtrim ( const std::string& s ) {
	return rtrim ( s , whitespace );
}

std::string StringTool::rtrim ( const std::string& s , const std::string& match ) {
	auto end = s.find_last_not_of ( match );
	if ( end == std::string::npos ) return "";
	return s.substr ( 0 , end + 1 );
}

void StringTool::trim ( std::string& s ) {
	trim ( s , whitespace );
}

void StringTool::trim ( std::string& s , const std::string& match ) {
	auto first = s.find_first_not_of ( match );

	// 全是空白（或空串）
	if ( first == std::string::npos ) {
		s.clear ( );
		return;
	}

	auto last = s.find_last_not_of ( match );

	// 先删右边，再删左边
	s.erase ( last + 1 );          // 删除 [last+1, 末尾)
	s.erase ( 0 , first );         // 删除 [0, first)
}

void StringTool::ltrim ( std::string& s ) {
	ltrim ( s , whitespace );
}

void StringTool::ltrim ( std::string& s , const std::string& match ) {
	auto first = s.find_first_not_of ( match );

	if ( first == std::string::npos ) {
		s.clear ( );
		return;
	}

	s.erase ( 0 , first );
}

void StringTool::rtrim ( std::string& s ) {
	rtrim ( s , whitespace );
}

void StringTool::rtrim ( std::string& s , const std::string& match ) {
	auto last = s.find_last_not_of ( match );

	if ( last == std::string::npos ) {
		s.clear ( );
		return;
	}

	s.erase ( last + 1 );
}
