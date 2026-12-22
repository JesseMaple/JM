#pragma once

#include <string>
#include <unordered_map>

struct ModeHistory {
	int maxSteps = 0;
	int minSteps = 0;
	int playCount = 0;
	int winCount = 0;
};

using GameHistory = std::unordered_map<std::string , ModeHistory>;

class Repository {
	std::string configurePath;
	std::string gameHistory;

public:
	Repository ( const std::string& configurePath = "config.json", const std::string& gameHistory = "history.json" );

	void setGameMode ( const std::string& mode = "easy" );

	std::string getCurrentMode ( );

	GameHistory getHistory ( );

	void recordGame ( const std::string& mode , int steps , bool won );
};
