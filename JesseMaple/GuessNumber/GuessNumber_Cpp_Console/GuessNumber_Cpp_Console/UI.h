#pragma once

#include <unordered_map>
#include <string>
#include <functional>
#include <iostream>

class UI {
	const std::unordered_map<std::string , std::function<void ( )>> prompts = {
		{ "",[ this ] {
			helpPrompt ( );
			modePrompt ( );
			historyPrompt ( );
			quitPrompt ( );
		} },
		{ "help", [ this ] { helpPrompt ( ); } },
		{ "mode", [ this ] { modePrompt ( ); } },
		{ "history", [ this ] { historyPrompt ( ); } },
		{ "quit", [ this ] { quitPrompt ( ); } },
	};

	static void helpPrompt ( ) {
		std::cout << "help | [<help/mode/quit>] --show help prompts" << std::endl;
	}

	static void modePrompt ( ) {
		std::cout << "mode | <easy/medium/hard/impossible> --choose a difficulty" << std::endl;
	}

	static void historyPrompt ( ) {
		std::cout << "history --show game history" << std::endl;
	}

	static void quitPrompt ( ) {
		std::cout << "quit --quit the game/last level" << std::endl;
	}

public:

	void totalPrompts ( std::string ask = "" );

	void help ( );
};

