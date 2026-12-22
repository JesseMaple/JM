#include "UI.h"
#include "StringTool.h"
#include <unordered_map>
#include <string>
#include <functional>
#include <stdexcept>

#include <unordered_set>


class Game {
	std::string currentMode = "easy";
	std::unordered_set<std::string> modes = {
		"easy", "medium", "hard", "impossible"
	};

public:
	void updateCurrentMode ( ) {
		std::cout << "mode >";
		std::string input;
		std::cin >> input;
		StringTool::trim ( input );
		if ( modes.contains ( input ) ) {
			currentMode = input;
		}
		else {
			std::cerr << "No such mode" << std::endl;
		}
	}

	std::string getCurrentMode ( ) {
		return currentMode;
	}
};


int main ( ) {
	UI ui;
	Game game;
	ui.totalPrompts ( "" );

	std::unordered_map<std::string , std::function<void ( )>> funcs = {
		{ "help", [ &ui ] { ui.help ( ); } },
		{ "mode", [ &game ] { game.updateCurrentMode ( ); } },
		{ "quit", [ ] { std::exit ( 0 ); } },
	};

	while ( true ) {
		std::cout << "GuessNumber > ";
		std::string input;
		std::cin >> input;
		StringTool::trim ( input );
		try {
			std::function<void ( )> func = funcs.at ( input );
			func ( );
		}
		catch ( const std::out_of_range& e ) {
			std::cerr << "Unknown command" << std::endl;
		}
	}
}
