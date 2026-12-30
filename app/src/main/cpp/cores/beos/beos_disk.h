// PocketPlug - turning the user's BeOS disc into the PC's hard disk, and their files into a CD BeOS can read
// SPDX-License-Identifier: BSD-3-Clause
#pragma once
#include <cstdint>
#include <functional>
#include <string>
#include <vector>

struct BeosDisc {
    int64_t volume = -1;        // where the Intel BeOS volume starts, in bytes of plain 2048-byte sectors
    int64_t volumeSize = 0;
    std::string name;           // the volume's own name ("BeOS 5 Pro Edition")
    std::vector<uint8_t> boot;  // the disc's 1.44 MB start floppy (empty: the disc has none)
    bool powerPc = false;       // there's a PowerPC volume on it (which a PC can't start)
};

// Looks through a disc image (.iso / .img / .bin with 2048, 2336 or 2352-byte sectors, or BeOS 5 Personal Edition's image.be)
bool beosFind(const std::string& path, BeosDisc& out, std::string& error, const std::function<void(int percent)>& progress = nullptr);

// Writes the volume as a hard disk with an MBR and grows it to diskMb (free space to install things in); false: no room or unreadable
bool beosMakeDisk(const std::string& path, const BeosDisc& d, const std::string& out, int diskMb, std::string& error, const std::function<void(int percent)>& progress = nullptr);

// An ISO 9660 disc (with Joliet's long names) holding the files, for the PC's CD drive
struct DiscFile { std::string name, path; };
bool makeIso(const std::vector<DiscFile>& files, const std::string& label, const std::string& out, std::string& error);
