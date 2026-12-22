#pragma once

#include <string>
#include <unordered_map>
#include <vector>

class JSONTool {
	std::string filepath;
	std::string docInst;

public:
	JSONTool ( const std::string& filepath );

	std::string doc ( );
	std::string doc ( const std::string& filepath );
	std::unordered_map<std::string , std::string> obj ( );
	std::unordered_map<std::string , std::string> obj ( const std::string& docInst );

	// 把对象写回当前文件。rawValues 为 false 时所有值按 JSON 字符串写出；
	// rawValues 为 true 时值原样写入（用于嵌套对象或数字）。
	bool writeObj ( const std::unordered_map<std::string , std::string>& obj , bool rawValues = false );
};
