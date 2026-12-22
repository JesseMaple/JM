#include "Repository.h"
#include "JSONTool.h"

#include <sstream>
#include <vector>

namespace {

const std::vector<std::string> kModes = { "easy", "medium", "hard", "impossible" };

std::string normalizeMode ( const std::string& mode ) {
	if ( mode == "eazy" ) return "easy";
	if ( mode == "midium" ) return "medium";
	if ( mode == "imposible" ) return "impossible";
	return mode;
}

int parseIntOrDefault ( const std::string& text ) {
	try {
		return std::stoi ( text );
	}
	catch ( ... ) {
		return 0;
	}
}

std::string historyToJson ( const ModeHistory& h ) {
	std::ostringstream out;
	out << "{ \"maxsteps\" : " << h.maxSteps
		<< ", \"minsteps\" : " << h.minSteps
		<< ", \"playcount\" : " << h.playCount
		<< ", \"wincount\" : " << h.winCount << " }";
	return out.str ( );
}

} // namespace

Repository::Repository ( const std::string& configurePath , const std::string& gameHistory ) :
	configurePath ( configurePath ) , gameHistory ( gameHistory ) {}

void Repository::setGameMode ( const std::string& mode ) {
	JSONTool jt { configurePath };
	auto objInst = jt.obj ( );
	objInst [ "mode" ] = normalizeMode ( mode );
	jt.writeObj ( objInst );
}

std::string Repository::getCurrentMode ( ) {
	JSONTool jt { configurePath };
	auto objInst = jt.obj ( );
	auto it = objInst.find ( "mode" );
	if ( it == objInst.end ( ) ) return "easy";
	return normalizeMode ( it->second );
}

GameHistory Repository::getHistory ( ) {
	GameHistory history;
	for ( const auto& mode : kModes ) {
		history[mode] = ModeHistory { };
	}

	JSONTool jt { gameHistory };
	auto top = jt.obj ( );
	for ( const auto& [ mode , raw ] : top ) {
		if ( raw.empty ( ) || raw.front ( ) != '{' ) continue;

		JSONTool inner { gameHistory };
		auto stats = inner.obj ( raw );
		if ( stats.empty ( ) ) continue;

		ModeHistory h;
		auto it = stats.find ( "maxsteps" );
		if ( it != stats.end ( ) ) h.maxSteps = parseIntOrDefault ( it->second );
		it = stats.find ( "minsteps" );
		if ( it != stats.end ( ) ) h.minSteps = parseIntOrDefault ( it->second );
		it = stats.find ( "playcount" );
		if ( it != stats.end ( ) ) h.playCount = parseIntOrDefault ( it->second );
		it = stats.find ( "wincount" );
		if ( it != stats.end ( ) ) h.winCount = parseIntOrDefault ( it->second );
		history[normalizeMode ( mode )] = h;
	}
	return history;
}

void Repository::recordGame ( const std::string& mode , int steps , bool won ) {
	// 刚进入游戏、一次有效猜测都没有就退出，不算玩过。
	if ( steps <= 0 ) return;

	GameHistory history = getHistory ( );
	ModeHistory& h = history[normalizeMode ( mode )];

	if ( steps > h.maxSteps ) h.maxSteps = steps;
	if ( h.minSteps == 0 || steps < h.minSteps ) h.minSteps = steps;
	++h.playCount;
	if ( won ) ++h.winCount;

	std::unordered_map<std::string , std::string> raw;
	for ( const auto& [ name , stats ] : history ) {
		raw[name] = historyToJson ( stats );
	}

	JSONTool jt { gameHistory };
	jt.writeObj ( raw , true );
}
