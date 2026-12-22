#include "JSONTool.h"
#include "StringTool.h"

#include <algorithm>
#include <cstdint>
#include <fstream>
#include <iostream>
#include <vector>

namespace {

void appendUtf8 ( std::string& out , std::uint32_t cp ) {
	if ( cp <= 0x7F ) {
		out.push_back ( static_cast<char>( cp ) );
	}
	else if ( cp <= 0x7FF ) {
		out.push_back ( static_cast<char>( 0xC0 | ( cp >> 6 ) ) );
		out.push_back ( static_cast<char>( 0x80 | ( cp & 0x3F ) ) );
	}
	else if ( cp <= 0xFFFF ) {
		out.push_back ( static_cast<char>( 0xE0 | ( cp >> 12 ) ) );
		out.push_back ( static_cast<char>( 0x80 | ( ( cp >> 6 ) & 0x3F ) ) );
		out.push_back ( static_cast<char>( 0x80 | ( cp & 0x3F ) ) );
	}
	else if ( cp <= 0x10FFFF ) {
		out.push_back ( static_cast<char>( 0xF0 | ( cp >> 18 ) ) );
		out.push_back ( static_cast<char>( 0x80 | ( ( cp >> 12 ) & 0x3F ) ) );
		out.push_back ( static_cast<char>( 0x80 | ( ( cp >> 6 ) & 0x3F ) ) );
		out.push_back ( static_cast<char>( 0x80 | ( cp & 0x3F ) ) );
	}
}

std::string escapeJsonString ( const std::string& s ) {
	std::string out;
	out.reserve ( s.size ( ) + 2 );
	out.push_back ( '"' );
	for ( unsigned char c : s ) {
		switch ( c ) {
		case '"': out += "\\\""; break;
		case '\\': out += "\\\\"; break;
		case '\b': out += "\\b"; break;
		case '\f': out += "\\f"; break;
		case '\n': out += "\\n"; break;
		case '\r': out += "\\r"; break;
		case '\t': out += "\\t"; break;
		default:
			if ( c < 0x20 ) {
				const char hex[] = "0123456789abcdef";
				out += "\\u00";
				out.push_back ( hex[( c >> 4 ) & 0x0F] );
				out.push_back ( hex[c & 0x0F] );
			}
			else {
				out.push_back ( static_cast<char>( c ) );
			}
		}
	}
	out.push_back ( '"' );
	return out;
}

// 只解析扁平的 JSON 对象：
//   { "key" : "string", "num" : 123, "flag" : true }
// 数字、true/false/null 以原始文本存进 map<string,string>。
class FlatJsonParser {
public:
	explicit FlatJsonParser ( const std::string& text ) : text ( text ) {}

	bool parseObject ( std::unordered_map<std::string , std::string>& out ) {
		out.clear ( );
		skipWhitespace ( );
		if ( !consume ( '{' ) ) return false;

		skipWhitespace ( );
		if ( consume ( '}' ) ) {
			skipWhitespace ( );
			return pos == text.size ( );
		}

		while ( true ) {
			skipWhitespace ( );
			std::string key;
			if ( !parseString ( key ) ) return false;

			skipWhitespace ( );
			if ( !consume ( ':' ) ) return false;

			skipWhitespace ( );
			std::string value;
			if ( !parseValue ( value ) ) return false;
			out[key] = value;

			skipWhitespace ( );
			if ( consume ( ',' ) ) {
				skipWhitespace ( );
				if ( consume ( '}' ) ) break;  // 容忍尾随逗号
				continue;
			}
			if ( consume ( '}' ) ) break;
			return false;
		}

		skipWhitespace ( );
		return pos == text.size ( );
	}

private:
	const std::string& text;
	std::size_t pos = 0;

	void skipWhitespace ( ) {
		while ( pos < text.size ( ) &&
			( text[pos] == ' ' || text[pos] == '\t' || text[pos] == '\n' || text[pos] == '\r' ) ) {
			++pos;
		}
	}

	char peek ( ) const {
		return pos < text.size ( ) ? text[pos] : '\0';
	}

	bool consume ( char c ) {
		if ( peek ( ) != c ) return false;
		++pos;
		return true;
	}

	bool parseHex4 ( std::uint32_t& value ) {
		if ( pos + 4 > text.size ( ) ) return false;
		value = 0;
		for ( int i = 0; i < 4; ++i ) {
			char c = text[pos++];
			value <<= 4;
			if ( c >= '0' && c <= '9' ) value += static_cast<std::uint32_t>( c - '0' );
			else if ( c >= 'a' && c <= 'f' ) value += static_cast<std::uint32_t>( c - 'a' + 10 );
			else if ( c >= 'A' && c <= 'F' ) value += static_cast<std::uint32_t>( c - 'A' + 10 );
			else return false;
		}
		return true;
	}

	bool parseString ( std::string& out ) {
		if ( !consume ( '"' ) ) return false;
		out.clear ( );

		while ( pos < text.size ( ) ) {
			char c = text[pos++];
			if ( c == '"' ) return true;

			if ( c == '\\' ) {
				if ( pos >= text.size ( ) ) return false;
				char escape = text[pos++];
				switch ( escape ) {
				case '"': out.push_back ( '"' ); break;
				case '\\': out.push_back ( '\\' ); break;
				case '/': out.push_back ( '/' ); break;
				case 'b': out.push_back ( '\b' ); break;
				case 'f': out.push_back ( '\f' ); break;
				case 'n': out.push_back ( '\n' ); break;
				case 'r': out.push_back ( '\r' ); break;
				case 't': out.push_back ( '\t' ); break;
				case 'u': {
					std::uint32_t cp = 0;
					if ( !parseHex4 ( cp ) ) return false;
					if ( cp >= 0xD800 && cp <= 0xDBFF ) {
						if ( pos + 2 > text.size ( ) || text[pos] != '\\' || text[pos + 1] != 'u' ) return false;
						pos += 2;
						std::uint32_t low = 0;
						if ( !parseHex4 ( low ) || low < 0xDC00 || low > 0xDFFF ) return false;
						cp = 0x10000 + ( ( cp - 0xD800 ) << 10 ) + ( low - 0xDC00 );
					}
					else if ( cp >= 0xDC00 && cp <= 0xDFFF ) {
						return false;
					}
					appendUtf8 ( out , cp );
					break;
				}
				default:
					return false;
				}
			}
			else if ( static_cast<unsigned char>( c ) < 0x20 ) {
				return false;
			}
			else {
				out.push_back ( c );
			}
		}
		return false;
	}

	bool captureComposite ( std::string& out ) {
		std::size_t start = pos;
		std::vector<char> stack;
		bool inString = false;

		while ( pos < text.size ( ) ) {
			char c = text[pos];
			if ( inString ) {
				if ( c == '\\' ) {
					pos += 2;
					continue;
				}
				if ( c == '"' ) inString = false;
				++pos;
				continue;
			}

			if ( c == '"' ) {
				inString = true;
			}
			else if ( c == '{' || c == '[' ) {
				stack.push_back ( c );
			}
			else if ( c == '}' || c == ']' ) {
				if ( stack.empty ( ) ) return false;
				char open = stack.back ( );
				if ( ( open == '{' && c != '}' ) || ( open == '[' && c != ']' ) ) return false;
				stack.pop_back ( );
				if ( stack.empty ( ) ) {
					++pos;
					out = text.substr ( start , pos - start );
					return true;
				}
			}
			++pos;
		}
		return false;
	}

	bool parseValue ( std::string& out ) {
		if ( peek ( ) == '"' ) {
			return parseString ( out );
		}
		if ( peek ( ) == '{' || peek ( ) == '[' ) {
			return captureComposite ( out );
		}

		std::size_t start = pos;
		while ( pos < text.size ( ) ) {
			char c = text[pos];
			if ( c == ',' || c == '}' || c == ' ' || c == '\t' || c == '\n' || c == '\r' ) break;
			++pos;
		}
		if ( pos == start ) return false;
		out = text.substr ( start , pos - start );
		return true;
	}
};

} // namespace

JSONTool::JSONTool ( const std::string& filepath ) : filepath ( StringTool::trim ( filepath ) ) {}

std::string JSONTool::doc ( ) {
	return doc ( filepath );
}

std::string JSONTool::doc ( const std::string& filepath ) {
	std::ifstream in ( StringTool::trim ( filepath ) );
	if ( !in ) {
		std::cerr << "Cannot open file: " << filepath << std::endl;
		docInst.clear ( );
		return "";
	}

	std::string line;
	std::string total;
	while ( std::getline ( in , line ) ) {
		total += line;
	}
	docInst = total;
	StringTool::trim ( docInst );
	return docInst;
}

std::unordered_map<std::string , std::string> JSONTool::obj ( ) {
	if ( docInst.empty ( ) ) {
		doc ( );
		if ( docInst.empty ( ) ) return {};
	}
	return obj ( docInst );
}

std::unordered_map<std::string , std::string> JSONTool::obj ( const std::string& docInst ) {
	std::unordered_map<std::string , std::string> result;
	FlatJsonParser parser ( docInst );
	if ( !parser.parseObject ( result ) ) {
		std::cerr << "Invalid JSON in file: " << filepath << std::endl;
		return {};
	}
	return result;
}

bool JSONTool::writeObj ( const std::unordered_map<std::string , std::string>& obj , bool rawValues ) {
	std::ofstream out ( filepath );
	if ( !out ) {
		std::cerr << "Cannot write file: " << filepath << std::endl;
		return false;
	}

	std::vector<std::string> keys;
	keys.reserve ( obj.size ( ) );
	for ( const auto& entry : obj ) {
		keys.push_back ( entry.first );
	}
	std::sort ( keys.begin ( ) , keys.end ( ) );

	out << "{\n";
	for ( std::size_t i = 0; i < keys.size ( ); ++i ) {
		out << "    " << escapeJsonString ( keys[i] ) << " : ";
		if ( rawValues ) {
			out << obj.at ( keys[i] );
		}
		else {
			out << escapeJsonString ( obj.at ( keys[i] ) );
		}
		if ( i + 1 < keys.size ( ) ) out << ",";
		out << "\n";
	}
	out << "}\n";
	return true;
}
