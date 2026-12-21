#include "UI.h"
#include "StringTool.h"

void UI::totalPrompts ( std::string ask ) {
	try {
		std::function<void ( )> func = prompts.at ( ask );
		func ( );
	}
	catch ( const std::out_of_range& e ) {
		std::cerr << "No such prompt" << std::endl;
	}
}

void UI::help ( ) {
	totalPrompts ( "" );
	std::cout << "help >";
	std::unordered_map<std::string , std::function<void ( )>> choices = {
		{ "help", [ this ] { helpPrompt ( ); } },
		{ "mode", [ this ] { modePrompt ( ); } },
		{ "history", [ this ] { historyPrompt ( ); } },
		{ "quit", [ this ] { quitPrompt ( ); } },
	};
	std::string input;
	std::cin >> input;
	StringTool::trim ( input );
	try {
		std::function<void ( )> func = choices.at ( input );
		func ( );
	}
	catch ( const std::out_of_range& e ) {
		std::cerr << "No such prompt" << std::endl;
	}
}