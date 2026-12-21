#pragma once

#include <string>

class StringTool {
	inline static constexpr const char* whitespace = " \t\n\r\f\v";

public:
	static std::string trim ( const std::string& s );
	static std::string ltrim ( const std::string& s );
	static std::string rtrim ( const std::string& s );
	static void trim ( std::string& s );
	static void ltrim ( std::string& s );
	static void rtrim ( std::string& s );
};

