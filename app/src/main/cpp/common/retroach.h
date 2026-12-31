// PocketPlug - RetroAchievements through rcheevos' rc_client, softcore only.
// SPDX-License-Identifier: GPL-3.0-or-later
//
// The app does the HTTP: rc_client's server calls are queued here as requests, taken with
// takeRequests(), and their responses handed back with httpDone(). Responses are applied, and
// rc_client's callbacks run, inside frame() on the emulation thread, with the core's memory
// readable. Everything rc_client reports is turned into text events for the app (events()).
//
// Events, fields separated by 0x1f:
//   login  ok  <display name>  <user name>  <token>  <score>      login  fail  <message>
//   game   ok  <title>  <unlocked>  <total>  <points>  <badge url>  game  fail  <message>
//   unlock <title>  <description>  <points>  <badge url>
//   mastered <title>
//   message <text>
#pragma once
#include "../core_api.h"
#include <string>
#include <vector>

namespace retroach {

struct Request { int id; std::string url, post, contentType; };

void init(const std::string& userAgent);
void loginPassword(const std::string& user, const std::string& password);
void loginToken(const std::string& user, const std::string& token);
void logout();
bool loggedIn();
/** identify a game file (hash) for an RA console id and load its achievements; memory from core */
void loadGame(Core* core, int consoleId, const std::string& path);
void unloadGame(Core* core);   // also when the core goes away
/** after a frame ran (ran = true) or while paused (ran = false) */
void frame(bool ran);
/** the answers alone, with no machine running (the main screen signing in) */
void idle();
void reset();            // the machine was reset
/** RetroAchievements' progress (counters, primed conditions) to keep with a save state; false if no game */
bool saveProgress(std::vector<uint8_t>& out);
/** a save state was loaded, with the progress saved with it (empty: none, the checks start afresh) */
void stateLoaded(const std::vector<uint8_t>& progress = {});
void takeRequests(std::vector<Request>& out);
void httpDone(int id, int status, const std::string& body);
void events(std::vector<std::string>& out);
/** the User-Agent the requests are to be sent with */
const std::string& userAgent();

}
