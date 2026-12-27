// PocketPlug - files as melonDS sees them (see nand_overlay.h)
// SPDX-License-Identifier: GPL-3.0-or-later

#include "nand_overlay.h"
#include <algorithm>
#include <cstring>
#include <fcntl.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <unistd.h>
#include "xxhash/xxhash.h"

namespace ppds {

NandOverlay::~NandOverlay() { if (m_map) munmap(const_cast<uint8_t*>(m_map), size_t(m_size)); }

bool NandOverlay::open(const std::string& path)
{
    int fd = ::open(path.c_str(), O_RDONLY | O_CLOEXEC);
    if (fd < 0) return false;
    struct stat st;
    if (fstat(fd, &st) || st.st_size < 0x1000000) { ::close(fd); return false; }
    void* p = mmap(nullptr, size_t(st.st_size), PROT_READ, MAP_PRIVATE, fd, 0);
    ::close(fd);
    if (p == MAP_FAILED) return false;
    m_map = static_cast<const uint8_t*>(p);
    m_size = uint64_t(st.st_size);
    return true;
}

void NandOverlay::sector(uint32_t n, uint8_t* out) const
{
    auto c = m_changed.find(n);
    if (c != m_changed.end()) { std::memcpy(out, c->second.data(), 512); return; }
    auto i = m_installed.find(n);
    if (i != m_installed.end()) { std::memcpy(out, i->second.data(), 512); return; }
    uint64_t pos = uint64_t(n) * 512;
    size_t have = pos < m_size ? size_t(std::min<uint64_t>(512, m_size - pos)) : 0;
    std::memcpy(out, m_map + pos, have);
    std::memset(out + have, 0, 512 - have);
}

bool NandOverlay::read(uint64_t pos, void* buf, size_t n) const
{
    if (!m_map || pos + n > m_size) return false;
    auto* out = static_cast<uint8_t*>(buf);
    while (n) {
        uint8_t s[512];
        size_t off = size_t(pos & 511), take = std::min(n, 512 - off);
        sector(uint32_t(pos >> 9), s);
        std::memcpy(out, s + off, take);
        out += take; pos += take; n -= take;
    }
    return true;
}

bool NandOverlay::write(uint64_t pos, const void* buf, size_t n)
{
    if (!m_map || pos + n > m_size) return false;
    auto* in = static_cast<const uint8_t*>(buf);
    while (n) {
        uint8_t s[512];
        size_t off = size_t(pos & 511), take = std::min(n, 512 - off);
        uint32_t num = uint32_t(pos >> 9);
        sector(num, s);
        if (std::memcmp(s + off, in, take)) {
            std::memcpy(s + off, in, take);
            std::memcpy(m_changed[num].data(), s, 512);
            m_writes++;
        }
        in += take; pos += take; n -= take;
    }
    return true;
}

void NandOverlay::freeze()
{
    for (auto& c : m_changed) m_installed[c.first] = c.second;
    m_changed.clear();
}

uint64_t NandOverlay::baseId() const
{
    XXH64_state_t* st = XXH64_createState();
    XXH64_reset(st, m_size);
    // the boot area and the footer tell one console's image from another's
    if (m_map) { XXH64_update(st, m_map, 0x400); XXH64_update(st, m_map + m_size - 64, 64); }
    for (auto& i : m_installed) { XXH64_update(st, &i.first, 4); XXH64_update(st, i.second.data(), 512); }
    uint64_t h = XXH64_digest(st);
    XXH64_freeState(st);
    return h;
}

void NandOverlay::saveChanges(std::vector<uint8_t>& out) const
{
    size_t at = out.size();
    out.resize(at + m_changed.size() * 516);
    for (auto& c : m_changed) {
        std::memcpy(&out[at], &c.first, 4);
        std::memcpy(&out[at + 4], c.second.data(), 512);
        at += 516;
    }
}

bool NandOverlay::loadChanges(const uint8_t* p, size_t n)
{
    if (n % 516) return false;
    std::map<uint32_t, Sector> in;
    for (; n; p += 516, n -= 516) {
        uint32_t num;
        std::memcpy(&num, p, 4);
        if (uint64_t(num) * 512 >= m_size) return false;
        std::memcpy(in[num].data(), p + 4, 512);
    }
    m_changed.swap(in);
    m_writes++;
    return true;
}

}
