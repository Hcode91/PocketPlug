// PocketPlug - English for programs of home computers that write on a screen of letters
// SPDX-License-Identifier: BSD-3-Clause
//
// The core hands over a copy of its screen's letters before it draws them; phrases that are in the list are changed in
// that copy, so the English appears in the machine's own letters and colours. The machine's memory isn't touched.
//
// assets/translations/<machine>.txt, one phrase a line, '#' starts a comment:
//     ORIGINAL | English
// '~' in the original stands for any one letter that isn't ASCII (umlauts a program drew itself). A phrase may run on from one row of the
// screen to the next; its English is then broken at words. English that's longer than the original uses the empty places behind it.
#pragma once
#include <algorithm>
#include <cstdint>
#include <string>
#include <unordered_map>
#include <vector>

class ScreenText {
public:
    bool parse(const std::string& text, std::string& error)
    {
        m_list.clear(); m_cut = 0;
        size_t at = 0; int n = 0;
        while (at < text.size()) {
            size_t e = text.find('\n', at); if (e == std::string::npos) e = text.size();
            std::string l = text.substr(at, e - at); at = e + 1; n++;
            while (!l.empty() && (l.back() == '\r' || l.back() == ' ')) l.pop_back();
            if (l.empty() || l[0] == '#') continue;
            size_t b = l.find(" |");
            if (b == std::string::npos || !b) { error = "line " + std::to_string(n) + ": no |"; return false; }
            Phrase p { l.substr(0, b), b + 3 <= l.size() ? l.substr(b + 3) : std::string() };
            m_list[uint8_t(p.from[0])].push_back(std::move(p));
        }
        for (auto& k : m_list) std::stable_sort(k.second.begin(), k.second.end(), [](const Phrase& a, const Phrase& b) { return a.from.size() > b.from.size(); });
        return true;
    }

    // c: the codes of rows * cols places, changed where a phrase stands
    void apply(uint8_t* c, int cols, int rows)
    {
        change(c, cols, rows);
        // letter sets of a program's own often stand 128 places on
        const int all = cols * rows;
        if (std::count_if(c, c + all, [](uint8_t d) { return d >= 0xa0 && letter(d & 127); }) < 12) return;
        m_high.resize(size_t(all));
        for (int i = 0; i < all; i++) m_high[size_t(i)] = c[i] >= 0xa0 ? c[i] & 127 : 1;
        m_was = m_high; change(m_high.data(), cols, rows);
        for (int i = 0; i < all; i++) if (m_high[size_t(i)] != m_was[size_t(i)]) c[i] = m_high[size_t(i)] | 128;
    }
    int cut() const { return m_cut; }      // how often something didn't fit, for the tests

private:
    void change(uint8_t* c, int cols, int rows)
    {
        const int all = cols * rows;
        for (int i = 0; i < all;) {
            auto k = m_list.find(c[i]);
            if (k == m_list.end() && !letter(c[i]) && c[i] > ' ') k = m_list.find('~');
            if (k == m_list.end() || (i % cols && letter(c[i]) && letter(c[i - 1]))) { i++; continue; }
            const Phrase* hit = nullptr;
            for (auto& p : k->second) if (is(c, i, cols, all, p.from)) { hit = &p; break; }
            if (!hit) { i++; continue; }
            i = put(c, i, int(hit->from.size()), hit->to, cols);
        }
    }
    struct Phrase { std::string from, to; };
    static bool letter(uint8_t c) { return (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z'); }
    static bool is(const uint8_t* c, int i, int cols, int all, const std::string& p)
    {
        int n = int(p.size());
        if (i + n > all) return false;
        for (int j = 0; j < n; j++) {
            uint8_t d = c[i + j];
            if (p[size_t(j)] == '~' ? letter(d) || (d >= '0' && d <= '9') || d == ' ' : d != uint8_t(p[size_t(j)])) return false;
        }
        return !(i + n < all && (i + n) % cols && letter(c[i + n - 1]) && letter(c[i + n]));
    }
    int put(uint8_t* c, int i, int n, const std::string& to, int cols)
    {
        int end = i + n, stop = ((end - 1) / cols + 1) * cols, room = end;
        while (room < stop && c[room] == ' ') room++;
        if (room < stop && room > end) room--;              // one place stays free before what follows
        std::vector<int> spot(to.size()); int at = i; bool fits = true;
        for (size_t w = 0; w < to.size();) {                // word by word
            size_t e = to.find(' ', w); if (e == std::string::npos) e = to.size();
            int len = int(e - w);
            if (at % cols + len > cols && len < cols) at = (at / cols + 1) * cols;
            if (at + len > room) { fits = false; break; }
            for (size_t q = w; q < e; q++) spot[q] = at++;
            if (e < to.size()) { spot[e] = at; if (at < room && (at % cols || at == i)) at++; }
            w = e + 1;
        }
        if (!fits) { at = i; for (auto& s : spot) s = at++; if (at > room) m_cut++; }
        std::fill(c + i, c + end, uint8_t(' '));
        for (size_t q = 0; q < to.size(); q++) if (spot[q] < room) c[spot[q]] = uint8_t(to[q]);
        return std::max(end, std::min(at, room));
    }
    std::unordered_map<uint8_t, std::vector<Phrase>> m_list;
    std::vector<uint8_t> m_high, m_was;
    int m_cut = 0;
};
