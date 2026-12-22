#include "UI.h"
#include "StringTool.h"

#include <algorithm>
#include <utility>
#include <vector>

void UI::totalPrompts ( std::string ask ) {
	try {
		std::function<void ( )> func = prompts.at ( ask );
		func ( );
	}
	catch ( const std::out_of_range& e ) {
		std::cerr << "No such prompt" << std::endl;
	}
}

void UI::showHistory ( const GameHistory& history ) {
	if ( history.empty ( ) ) {
		std::cout << "No history" << std::endl;
		return;
	}

	const std::vector<std::string> order = { "easy", "medium", "hard", "impossible" };
	std::vector<std::string> keys;
	for ( const auto& mode : order ) {
		if ( history.find ( mode ) != history.end ( ) ) keys.push_back ( mode );
	}
	for ( const auto& entry : history ) {
		if ( std::find ( keys.begin ( ) , keys.end ( ) , entry.first ) == keys.end ( ) ) {
			keys.push_back ( entry.first );
		}
	}

	for ( const auto& mode : keys ) {
		const ModeHistory& h = history.at ( mode );
		std::cout << mode << ": maxsteps=" << h.maxSteps
			<< ", minsteps=" << h.minSteps
			<< ", playcount=" << h.playCount
			<< ", wincount=" << h.winCount << std::endl;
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
