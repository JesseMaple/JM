#include "UI.h"
#include "StringTool.h"
#include "Repository.h"
#include <unordered_map>
#include <string>
#include <functional>
#include <stdexcept>
#include <iostream>
#include <cstdlib>
#include <random>
#include <algorithm>
#include <ctime>

#include <unordered_set>

class Game {
	std::string currentMode = "easy";
	std::unordered_set<std::string> modes = {
		"easy", "medium", "hard", "impossible"
	};
	std::mt19937 rng { std::random_device { } ( ) };

	void startRound ( int& low , int& high , int& target ) {
		low = 1;
		high = 10;
		if ( currentMode == "medium" ) {
			low = 1;
			high = 100;
		}
		else if ( currentMode == "hard" ) {
			low = 1;
			high = 1000;
		}
		else if ( currentMode == "impossible" ) {
			const std::time_t now = std::time ( nullptr );
			std::tm localTime { };
#ifdef _MSC_VER
			localtime_s ( &localTime , &now );
#else
			std::tm* ptr = std::localtime ( &now );
			if ( ptr ) localTime = *ptr;
#endif
			const int minute = localTime.tm_min;
			const int hourMinute = localTime.tm_hour * 100 + localTime.tm_min;
			const int from = minute;
			int to = hourMinute;
			// 00:xx 时 0*100+minute == minute，区间会退化成一个点；
			// 这种情况临时扩大 100，避免生成两个不同数时死循环。
			if ( to <= from ) to = from + 100;

			std::uniform_int_distribution<int> edge ( from , to );
			int a = edge ( rng );
			int b = edge ( rng );
			while ( a == b ) {
				b = edge ( rng );
			}
			low = std::min ( a , b );
			high = std::max ( a , b );
		}

		std::uniform_int_distribution<int> targetDist ( low , high );
		target = targetDist ( rng );
		std::cout << "Guess a number between " << low << " and " << high << std::endl;
	}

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

	void updateCurrentMode ( const std::string& mode ) {
		currentMode = mode;
	}

	std::string getCurrentMode ( ) {
		return currentMode;
	}

	void play ( Repository& repo ) {
		int low = 1;
		int high = 10;
		int target = 0;
		startRound ( low , high , target );
		int steps = 0;

		while ( true ) {
			std::cout << "guess > ";
			std::string input;
			if ( !( std::cin >> input ) ) {
				if ( steps > 0 ) repo.recordGame ( currentMode , steps , false );
				return;
			}

			if ( input == "quit" ) {
				if ( steps > 0 ) repo.recordGame ( currentMode , steps , false );
				return;
			}

			int guess = 0;
			try {
				std::size_t pos = 0;
				guess = std::stoi ( input , &pos );
				if ( pos != input.size ( ) ) {
					throw std::invalid_argument ( "trailing characters" );
				}
			}
			catch ( ... ) {
				std::cerr << "Invalid number" << std::endl;
				continue;
			}

			if ( guess < low || guess > high ) {
				std::cerr << "Out of range" << std::endl;
				continue;
			}

			++steps;
			if ( guess == target ) {
				std::cout << "You win! Steps: " << steps << ". Next game starting..." << std::endl;
				repo.recordGame ( currentMode , steps , true );
				steps = 0;
				startRound ( low , high , target );
			}
			else if ( guess < target ) {
				std::cout << "Too low" << std::endl;
			}
			else {
				std::cout << "Too high" << std::endl;
			}
		}
	}
};


int main ( ) {
	UI ui;
	Game game;
	Repository repo;
	ui.totalPrompts ( "" );
	game.updateCurrentMode ( repo.getCurrentMode ( ) );

	std::unordered_map<std::string , std::function<void ( )>> funcs = {
		{ "help", [ &ui ] { ui.help ( ); } },
		{ "mode", [ &game , &repo ] {
			game.updateCurrentMode ( );
			repo.setGameMode ( game.getCurrentMode ( ) );
		} },
		{ "history", [ &ui , &repo ] {
			auto history = repo.getHistory ( );
			ui.showHistory ( history );
		} },
		{ "start", [ &game , &repo ] {
			game.play ( repo );
		} },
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
