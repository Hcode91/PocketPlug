// PocketPlug - RetroAchievements through rcheevos' rc_client, softcore only (see retroach.h)
// SPDX-License-Identifier: GPL-2.0-or-later

#include "retroach.h"
#define RC_CLIENT_SUPPORTS_HASH 1   // as rcheevos is built (CMakeLists.txt)
#include "../third_party/rcheevos/include/rc_client.h"
#include "../third_party/rcheevos/include/rc_consoles.h"
#include <algorithm>
#include <chrono>
#include <cstring>
#include <deque>
#include <map>
#include <mutex>

namespace retroach {
namespace {

std::recursive_mutex s_lock;
rc_client_t* s_client = nullptr;
Core* s_core = nullptr;
std::vector<MemRegion> s_mem;      // the core's memory, refreshed every frame
bool s_gameLoaded = false;
// the game the core runs, and whether it still has to be told about: no sign-in or no connection when it was started
std::string s_path;
int s_console = 0;
bool s_wantGame = false, s_loading = false, s_toldGame = false;
std::chrono::steady_clock::time_point s_nextTry;
int s_wait = 15;                   // seconds, doubling up to four minutes

struct Pending { rc_client_server_callback_t cb; void* data; };
int s_nextId = 1;
std::map<int, Pending> s_inFlight;
std::vector<Request> s_requests;   // waiting for the app to send
struct Done { int id; int status; std::string body; };
std::deque<Done> s_done;           // answered, applied in frame()
std::vector<std::string> s_events;
std::string s_userAgent;

const char SEP = '\x1f';

void event(std::initializer_list<std::string> fields)
{
    std::string e;
    for (auto& f : fields) { if (!e.empty()) e += SEP; e += f; }
    s_events.push_back(e);
}

std::string str(const char* s) { return s ? s : ""; }

uint32_t readMemory(uint32_t address, uint8_t* buffer, uint32_t n, rc_client_t*)
{
    // the regions laid end to end (Apple II: main RAM 0x00000, aux RAM 0x10000)
    uint32_t base = 0;
    for (auto& r : s_mem) {
        if (address >= base && address < base + r.size) {
            uint32_t off = address - base;
            uint32_t take = std::min<uint32_t>(n, uint32_t(r.size - off));
            std::memcpy(buffer, r.ptr + off, take);
            return take;
        }
        base += uint32_t(r.size);
    }
    return 0;
}

void serverCall(const rc_api_request_t* req, rc_client_server_callback_t cb, void* data, rc_client_t*)
{
    std::lock_guard<std::recursive_mutex> g(s_lock);
    int id = s_nextId++;
    s_inFlight[id] = { cb, data };
    s_requests.push_back({ id, str(req->url), str(req->post_data), str(req->content_type) });
}

void onEvent(const rc_client_event_t* e, rc_client_t* client)
{
    switch (e->type) {
    case RC_CLIENT_EVENT_ACHIEVEMENT_TRIGGERED: {
        const rc_client_achievement_t* a = e->achievement;
        char url[512] = "";
        rc_client_achievement_get_image_url(a, RC_CLIENT_ACHIEVEMENT_STATE_UNLOCKED, url, sizeof url);
        event({ "unlock", str(a->title), str(a->description), std::to_string(a->points), url });
        break;
    }
    case RC_CLIENT_EVENT_GAME_COMPLETED: {
        const rc_client_game_t* g = rc_client_get_game_info(client);
        event({ "mastered", g ? str(g->title) : "" });
        break;
    }
    case RC_CLIENT_EVENT_SERVER_ERROR:
        if (e->server_error) event({ "message", "RetroAchievements: " + str(e->server_error->error_message) });
        break;
    case RC_CLIENT_EVENT_DISCONNECTED:
        event({ "message", "RetroAchievements: offline, unlocks will be sent later" });
        break;
    case RC_CLIENT_EVENT_RECONNECTED:
        event({ "message", "RetroAchievements: back online, unlocks sent" });
        break;
    case RC_CLIENT_EVENT_RESET:
        // only raised when hardcore is switched on, which PocketPlug never does
        break;
    default:
        break;
    }
}

void onLogin(int result, const char* error, rc_client_t* client, void*)
{
    if (result == RC_ABORTED) return;                      // signed out in the meantime
    // "no" from the server is one thing, not getting through to it another: that one leaves the sign-in as it is
    if (result == RC_INVALID_CREDENTIALS || result == RC_EXPIRED_TOKEN) { event({ "login", "rejected", str(error) }); return; }
    if (result == RC_ACCESS_DENIED || result == RC_API_FAILURE) { event({ "login", "refused", str(error) }); return; }
    if (result != RC_OK) { event({ "login", "offline", str(error) }); return; }
    const rc_client_user_t* u = rc_client_get_user_info(client);
    event({ "login", "ok", str(u->display_name), str(u->username), str(u->token), std::to_string(u->score_casual) });
    s_nextTry = {}; s_wait = 15;                           // a game that was waiting for this goes in with the next frame
}

void onGame(int result, const char* error, rc_client_t* client, void*)
{
    s_loading = false;
    if (result == RC_ABORTED) return;                      // another game, or signed out
    if (result != RC_OK) {
        s_gameLoaded = false;
        if (result == RC_NO_GAME_LOADED) s_wantGame = false;
        else {
            s_nextTry = std::chrono::steady_clock::now() + std::chrono::seconds(s_wait); s_wait = std::min(s_wait * 2, 240);
            if (s_toldGame || result == RC_LOGIN_REQUIRED) return;
            s_toldGame = true;
        }
        event({ "game", "fail", result == RC_NO_GAME_LOADED ? "This one isn't a game RetroAchievements knows" : str(error) });
        return;
    }
    s_gameLoaded = true; s_wantGame = false; s_wait = 15;
    const rc_client_game_t* g = rc_client_get_game_info(client);
    rc_client_user_game_summary_t sum;
    rc_client_get_user_game_summary(client, &sum);
    event({ "game", "ok", g ? str(g->title) : "", std::to_string(sum.num_unlocked_achievements),
        std::to_string(sum.num_promoted_achievements), std::to_string(sum.points_unlocked) + "/" + std::to_string(sum.points_available),
        g ? str(g->badge_url) : "" });
}

void refreshMemory()
{
    s_mem.clear();
    if (s_core) s_core->memory(s_mem);
}

void beginGame()
{
    s_loading = true;
    rc_client_begin_identify_and_load_game(s_client, uint32_t(s_console), s_path.c_str(), nullptr, 0, onGame, nullptr);
}

/** applies the answers that came in */
void answers()
{
    while (!s_done.empty()) {
        Done d = std::move(s_done.front());
        s_done.pop_front();
        auto it = s_inFlight.find(d.id);
        if (it == s_inFlight.end()) continue;
        Pending p = it->second;
        s_inFlight.erase(it);
        rc_api_server_response_t resp;
        resp.body = d.body.c_str();
        resp.body_length = d.body.size();
        resp.http_status_code = d.status;
        p.cb(&resp, p.data);
    }
}

} // namespace

void init(const std::string& userAgent)
{
    std::lock_guard<std::recursive_mutex> g(s_lock);
    if (s_client) return;
    s_client = rc_client_create(readMemory, serverCall);
    rc_client_set_event_handler(s_client, onEvent);
    rc_client_set_hardcore_enabled(s_client, 0);   // softcore: save states and the rest stay allowed
    rc_client_set_allow_background_memory_reads(s_client, 0);
    char clause[128] = "";
    rc_client_get_user_agent_clause(s_client, clause, sizeof clause);
    s_userAgent = userAgent + " " + clause;
}

void loginPassword(const std::string& user, const std::string& password)
{
    std::lock_guard<std::recursive_mutex> g(s_lock);
    if (!s_client) return;
    rc_client_begin_login_with_password(s_client, user.c_str(), password.c_str(), onLogin, nullptr);
}

void loginToken(const std::string& user, const std::string& token)
{
    std::lock_guard<std::recursive_mutex> g(s_lock);
    if (!s_client) return;
    rc_client_begin_login_with_token(s_client, user.c_str(), token.c_str(), onLogin, nullptr);
}

void logout()
{
    std::lock_guard<std::recursive_mutex> g(s_lock);
    if (!s_client) return;
    rc_client_logout(s_client);
    s_gameLoaded = false; s_loading = false;
    s_wantGame = s_core && !s_path.empty();                // the next sign-in takes it up again
}

bool loggedIn()
{
    std::lock_guard<std::recursive_mutex> g(s_lock);
    return s_client && rc_client_get_user_info(s_client) != nullptr;
}

void loadGame(Core* core, int consoleId, const std::string& path)
{
    std::lock_guard<std::recursive_mutex> g(s_lock);
    if (!s_client) return;
    if (s_gameLoaded) rc_client_unload_game(s_client);
    s_gameLoaded = false;
    s_core = core;
    refreshMemory();
    s_path = path; s_console = consoleId; s_wantGame = true; s_toldGame = false; s_wait = 15;
    beginGame();
}

void unloadGame(Core* core)
{
    std::lock_guard<std::recursive_mutex> g(s_lock);
    if (!s_client || (core && core != s_core)) return;
    rc_client_unload_game(s_client);
    s_gameLoaded = false;
    s_wantGame = s_loading = false; s_path.clear();
    s_core = nullptr;
    s_mem.clear();
}

void frame(bool ran)
{
    std::lock_guard<std::recursive_mutex> g(s_lock);
    if (!s_client) return;
    refreshMemory();
    answers();
    if (s_wantGame && !s_loading && s_core && rc_client_get_user_info(s_client) && std::chrono::steady_clock::now() >= s_nextTry) beginGame();
    if (ran && s_gameLoaded && s_core) rc_client_do_frame(s_client);
    else rc_client_idle(s_client);
}

void idle()
{
    std::lock_guard<std::recursive_mutex> g(s_lock);
    if (s_client) answers();
}

void reset()
{
    std::lock_guard<std::recursive_mutex> g(s_lock);
    if (s_client && s_gameLoaded) rc_client_reset(s_client);
}

bool saveProgress(std::vector<uint8_t>& out)
{
    std::lock_guard<std::recursive_mutex> g(s_lock);
    out.clear();
    if (!s_client || !s_gameLoaded) return false;
    size_t n = rc_client_progress_size(s_client);
    if (!n) return false;
    out.resize(n);
    if (rc_client_serialize_progress_sized(s_client, out.data(), n) != RC_OK) { out.clear(); return false; }
    return true;
}

void stateLoaded(const std::vector<uint8_t>& progress)
{
    std::lock_guard<std::recursive_mutex> g(s_lock);
    if (!s_client || !s_gameLoaded) return;
    // with no progress saved alongside, every achievement's conditions start afresh
    if (progress.empty() || rc_client_deserialize_progress_sized(s_client, progress.data(), progress.size()) != RC_OK)
        rc_client_deserialize_progress_sized(s_client, nullptr, 0);
}

void takeRequests(std::vector<Request>& out)
{
    std::lock_guard<std::recursive_mutex> g(s_lock);
    out.swap(s_requests);
    s_requests.clear();
}

void httpDone(int id, int status, const std::string& body)
{
    std::lock_guard<std::recursive_mutex> g(s_lock);
    // network failures (status <= 0) are retryable: rc_client tries again later
    s_done.push_back({ id, status > 0 ? status : RC_API_SERVER_RESPONSE_RETRYABLE_CLIENT_ERROR, body });
}

void events(std::vector<std::string>& out)
{
    std::lock_guard<std::recursive_mutex> g(s_lock);
    out.swap(s_events);
    s_events.clear();
}

const std::string& userAgent() { return s_userAgent; }

}
