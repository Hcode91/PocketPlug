// PocketPlug - files as melonDS sees them, including a NAND that is never written to
// SPDX-License-Identifier: GPL-3.0-or-later
//
// The user's NAND image stays untouched: it is only read, and changed 512-byte sectors are kept
// in memory. They are in two layers, "installed" (what preparing the machine changed, the same
// every time) and "changed" (what the machine wrote since). A save state carries the second.
#pragma once
#include <array>
#include <cstdint>
#include <cstdio>
#include <map>
#include <memory>
#include <string>
#include <vector>

namespace ppds {

class NandOverlay {
public:
    ~NandOverlay();
    bool open(const std::string& path);
    uint64_t size() const { return m_size; }
    bool read(uint64_t pos, void* buf, size_t n) const;
    bool write(uint64_t pos, const void* buf, size_t n);

    void clear() { m_installed.clear(); m_changed.clear(); m_writes++; }
    /** everything written so far becomes the "installed" layer */
    void freeze();
    /** identifies the installed layer and the image below it */
    uint64_t baseId() const;
    /** counts writes that changed something */
    uint64_t writes() const { return m_writes; }

    void saveChanges(std::vector<uint8_t>& out) const;
    bool loadChanges(const uint8_t* p, size_t n);

private:
    using Sector = std::array<uint8_t, 512>;
    void sector(uint32_t n, uint8_t* out) const;
    const uint8_t* m_map = nullptr;
    uint64_t m_size = 0;
    std::map<uint32_t, Sector> m_installed, m_changed;
    uint64_t m_writes = 0;
};

}

namespace melonDS::Platform {
struct FileHandle {
    FILE* f = nullptr;
    ppds::NandOverlay* nand = nullptr;   // not owned
    int64_t pos = 0;
};
}
