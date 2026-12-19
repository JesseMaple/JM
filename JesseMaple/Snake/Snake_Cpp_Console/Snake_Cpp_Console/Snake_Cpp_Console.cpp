// Snake_Cpp_Console.cpp
// 贪吃蛇 —— C++ 版，由 C 版 Snake_C_Console 单文件重写。
// 规则与 C 版保持一致
//   - 蛇身：C 版手写双向循环链表 → 这里用 std::deque<Point>，头在 front
//   - 历史记录：C 版的 malloc 数组 → 这里用 std::vector<HistoryEntry>
//   - 文件读写：C 版 fopen/fgets → 这里用 std::ifstream / std::ofstream
//   - 状态：C 版是全局 game_data + game_init/game_destroy → 这里收进 Game 类

#define _CRT_SECURE_NO_WARNINGS

#include <iostream>
#include <vector>
#include <deque>
#include <string>
#include <fstream>
#include <random>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <ctime>
#include <cerrno>
#include <direct.h>
#include <conio.h>
#include <windows.h>

namespace {
    constexpr int kMapWidth = 40;
    constexpr int kMapHeight = 20;
    constexpr int kInitSnakeLength = 3;
    constexpr int kTickMs = 150;
    constexpr int kScorePerFood = 10;

    const char* const kDataDir = "game_data";
    const char* const kHistoryPath = "game_data/game_history.txt";
}

enum class Keys { Up, Down, Left, Right, Esc, Enter };

struct Point {
    int x;
    int y;
};

struct HistoryEntry {
    long long score;
    long long gameTime;
    long long timestamp;
};

class Game {
public:
    void init();
    void run();
    void destroy();

private:
    /* ---------- 界面 ---------- */
    static void gotoxy(int x, int y);
    static void hideCursor();
    void drawMap();
    void renderScore();
    void renderFood();
    void renderSnake();
    void clearCell(int x, int y);
    void renderPause();
    void gameOver();

    /* ---------- 输入 ---------- */
    static Keys processInput(Keys last);

    /* ---------- 规则 ---------- */
    void initSnake();
    void spawnFood();
    bool hitsWall(int x, int y) const;
    bool hitsSelf(int x, int y) const;
    void step(Keys key);

    /* ---------- 历史记录 ---------- */
    static bool ensureDataDir();
    bool loadHistory();
    long long maxScore() const;
    bool saveHistory();

    std::deque<Point> snake_;          // 头在 front，尾在 back
    Keys dir_ = Keys::Right;
    int foodX_ = 0;
    int foodY_ = 0;
    int score_ = 0;
    long long maxScore_ = 0;
    bool paused_ = false;
    bool end_ = false;
    bool initOk_ = false;
    time_t startTime_ = 0;
    std::vector<HistoryEntry> history_;
    std::mt19937 rng_;
};

/* ============================================================================
 *  入口
 * ========================================================================== */

int main() {
    Game game;
    game.init();
    game.run();
    game.destroy();
    return 0;
}

/* ============================================================================
 *  初始化 / 主循环 / 收尾
 * ========================================================================== */

void Game::init() {
    score_ = 0;
    paused_ = false;
    end_ = false;
    initOk_ = false;
    dir_ = Keys::Right;
    rng_.seed(static_cast<std::mt19937::result_type>(std::time(nullptr)));

    if (!loadHistory()) return;             // 与 C 版一致：历史读不出来就不开始

    maxScore_ = maxScore();
    if (maxScore_ < 0) maxScore_ = 0;      // 空历史时 maxScore() 返回 -1

    initSnake();
    if (static_cast<int>(snake_.size()) != kInitSnakeLength) return;

    spawnFood();

    startTime_ = std::time(nullptr);
    initOk_ = true;

    drawMap();
    hideCursor();
    renderScore();
    renderFood();
    renderSnake();
}

void Game::run() {
    if (!initOk_) return;

    while (!end_) {
        Keys key = processInput(dir_);

        if (key == Keys::Esc) {
            paused_ = !paused_;
        }
        else if (key == Keys::Enter && paused_) {
            end_ = true;
            break;
        }

        if (!paused_) {
            step(key);
        }
        else {
            renderPause();
        }

        Sleep(kTickMs);
    }
}

void Game::destroy() {
    // deque / vector 自己会释放，这里只剩「收尾动作」
    if (initOk_ && end_) {
        saveHistory();
        gameOver();
    }
}

/* ============================================================================
 *  规则
 * ========================================================================== */

void Game::initSnake() {
    snake_.clear();
    // 倒着 push_front，保证头部落在 (10, 10)，并且朝右
    for (int i = kInitSnakeLength - 1; i >= 0; --i) {
        snake_.push_front(Point{ 10 - i, 10 });
    }
}

void Game::spawnFood() {
    std::uniform_int_distribution<int> dx(1, kMapWidth - 2);
    std::uniform_int_distribution<int> dy(1, kMapHeight - 2);

    for (;;) {
        int x = dx(rng_);
        int y = dy(rng_);

        bool onSnake = false;
        for (const Point& p : snake_) {
            if (p.x == x && p.y == y) {
                onSnake = true;
                break;
            }
        }

        if (!onSnake) {
            foodX_ = x;
            foodY_ = y;
            return;
        }
    }
}

bool Game::hitsWall(int x, int y) const {
    return x <= 0 || x >= kMapWidth || y <= 0 || y >= kMapHeight;
}

bool Game::hitsSelf(int x, int y) const {
    // 不检查尾节点：只要没吃到食物，尾巴这一格马上会空出来
    for (size_t i = 0; i + 1 < snake_.size(); ++i) {
        if (snake_[i].x == x && snake_[i].y == y) return true;
    }
    return false;
}

void Game::step(Keys key) {
    // 防倒车：新方向不能与「当前行进方向」相反
    if ((key == Keys::Up && dir_ != Keys::Down) ||
        (key == Keys::Down && dir_ != Keys::Up) ||
        (key == Keys::Left && dir_ != Keys::Right) ||
        (key == Keys::Right && dir_ != Keys::Left)) {
        dir_ = key;
    }

    int nx = snake_.front().x;
    int ny = snake_.front().y;
    switch (dir_) {
    case Keys::Up:    --ny; break;
    case Keys::Down:  ++ny; break;
    case Keys::Left:  --nx; break;
    case Keys::Right: ++nx; break;
    default:          break;
    }

    if (hitsWall(nx, ny) || hitsSelf(nx, ny)) {
        end_ = true;
        return;
    }

    if (nx == foodX_ && ny == foodY_) {
        score_ += kScorePerFood;
        if (score_ > maxScore_) maxScore_ = score_;

        snake_.push_front(Point{ nx, ny });     // 吃到：不删尾，蛇变长
        renderSnake();
        spawnFood();
        renderFood();
        renderScore();
    }
    else {
        Point tail = snake_.back();
        snake_.push_front(Point{ nx, ny });
        snake_.pop_back();                      // 没吃到：删尾，长度不变

        clearCell(tail.x, tail.y);
        renderSnake();
    }
}

/* ============================================================================
 *  输入
 * ========================================================================== */

Keys Game::processInput(Keys last) {
    if (!_kbhit()) return last;

    int key = _getch();
    if (key == 0 || key == 224) {               // 方向键：前缀 + 扫描码
        switch (_getch()) {
        case 72: return Keys::Up;
        case 80: return Keys::Down;
        case 75: return Keys::Left;
        case 77: return Keys::Right;
        default: return last;
        }
    }

    switch (key) {
    case 'w': case 'W': return Keys::Up;
    case 's': case 'S': return Keys::Down;
    case 'a': case 'A': return Keys::Left;
    case 'd': case 'D': return Keys::Right;
    case 27:            return Keys::Esc;
    case 13:            return Keys::Enter;
    default:            return last;            // 其它按键忽略
    }
}

/* ============================================================================
 *  界面
 * ========================================================================== */

void Game::gotoxy(int x, int y) {
    COORD pos;
    pos.X = static_cast<SHORT>(x);
    pos.Y = static_cast<SHORT>(y);
    SetConsoleCursorPosition(GetStdHandle(STD_OUTPUT_HANDLE), pos);
}

void Game::hideCursor() {
    CONSOLE_CURSOR_INFO info;
    info.dwSize = 1;
    info.bVisible = FALSE;
    SetConsoleCursorInfo(GetStdHandle(STD_OUTPUT_HANDLE), &info);
}

void Game::drawMap() {
    for (int i = 0; i <= kMapWidth; ++i) {
        gotoxy(i, 0);           std::cout << '-';
        gotoxy(i, kMapHeight);  std::cout << '-';
    }
    for (int i = 0; i <= kMapHeight; ++i) {
        gotoxy(0, i);           std::cout << '|';
        gotoxy(kMapWidth, i);   std::cout << '|';
    }
}

void Game::renderScore() {
    gotoxy(kMapWidth + 2, 5);
    std::cout << "Score: " << score_ << "      ";
    gotoxy(kMapWidth + 2, 9);
    std::cout << "Max Score: " << maxScore_ << "      ";
}

void Game::renderFood() {
    gotoxy(foodX_, foodY_);
    std::cout << '$';
}

void Game::renderSnake() {
    for (size_t i = 0; i < snake_.size(); ++i) {
        gotoxy(snake_[i].x, snake_[i].y);
        std::cout << (i == 0 ? '@' : 'o');
    }
}

void Game::clearCell(int x, int y) {
    gotoxy(x, y);
    std::cout << ' ';
}

void Game::renderPause() {
    gotoxy(kMapWidth / 2 - 5, kMapHeight / 2);
    std::cout << "== PAUSED ==";
    gotoxy(kMapWidth / 2 - 10, kMapHeight / 2 + 2);
    std::cout << "Press ESC to resume, ENTER to quit";
}

void Game::gameOver() {
    std::system("cls");

    const int centerX = 25;
    const int centerY = 10;

    gotoxy(centerX - 5, centerY);
    std::cout << "GAME OVER!";

    gotoxy(centerX - 10, centerY + 2);
    std::cout << "====================";

    gotoxy(centerX - 8, centerY + 4);
    std::cout << "Final Score: " << score_;

    gotoxy(centerX - 8, centerY + 5);
    std::cout << "Highest Score: " << maxScore_;

    gotoxy(centerX - 10, centerY + 7);
    std::cout << "====================";

    gotoxy(centerX - 10, centerY + 10);
    std::cout << "Press any key to exit...";
    _getch();
}

/* ============================================================================
 *  历史记录（game_data/game_history.txt，每行 score|game_time|timestamp）
 * ========================================================================== */

bool Game::ensureDataDir() {
    if (_mkdir(kDataDir) == -1 && errno != EEXIST) return false;
    return true;
}

long long Game::maxScore() const {
    if (history_.empty()) return -1;            // 与 C 版 get_max_score 一致

    long long m = history_[0].score;
    for (size_t i = 1; i < history_.size(); ++i) {
        if (history_[i].score > m) m = history_[i].score;
    }
    return m;
}

bool Game::loadHistory() {
    history_.clear();

    if (!ensureDataDir()) return false;

    std::ifstream in(kHistoryPath);
    if (!in) {
        // 文件不存在：建一个空文件，历史为空，算成功
        std::ofstream out(kHistoryPath, std::ios::app);
        return static_cast<bool>(out);
    }

    std::string line;
    while (std::getline(in, line)) {
        HistoryEntry e{};
        if (std::sscanf(line.c_str(), "%lld|%lld|%lld",
                        &e.score, &e.gameTime, &e.timestamp) != 3) {
            history_.clear();
            return false;                       // 格式不对算失败，与 C 版一致
        }
        history_.push_back(e);
    }
    return true;
}

bool Game::saveHistory() {
    if (!ensureDataDir()) return false;

    std::ofstream out(kHistoryPath, std::ios::app);
    if (!out) return false;

    const long long gameTime = static_cast<long long>(std::time(nullptr) - startTime_);
    const long long timestamp = static_cast<long long>(std::time(nullptr));

    out << score_ << '|' << gameTime << '|' << timestamp << '\n';
    return static_cast<bool>(out);
}
