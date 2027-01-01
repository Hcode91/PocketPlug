// PocketPlug - a CD-i disc: .cue with its .bin files, .chd, or one plain image (.bin .iso .img) of 2352 or 2048 bytes a sector
// SPDX-License-Identifier: BSD-3-Clause
#pragma once
#include "../../common/chd/chd.h"
#include <cstdint>
#include <cstdio>
#include <memory>
#include <string>
#include <vector>

class CdiDisc {
public:
    struct Track {
        uint32_t start = 0, frames = 0;     // the disc's sectors, 0 = two seconds into it
        bool audio = false;
        int file = -1;                      // -1: silence
        uint64_t at = 0;                    // where its first sector is in the file
        uint32_t size = 2352;               // bytes of a sector in the file
        uint32_t gap = 0;                   // the first so many sectors of it aren't in the file
    };
    std::vector<Track> tracks;

    ~CdiDisc() { close(); }
    bool open(const std::string& path, std::string& error);
    void close();
    bool present() const { return !tracks.empty(); }
    uint32_t sectors() const { return tracks.empty() ? 0 : tracks.back().start + tracks.back().frames; }
    void read(uint32_t lba, uint8_t* buf2352);      // zeros where there's nothing; sound comes low byte first
    bool isCdi();                                   // "CD-RTOS" in its label

private:
    std::vector<FILE*> m_files;
    std::unique_ptr<ChdFile> m_chd;
};
