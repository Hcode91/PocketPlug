// SD card for the Zodiac's slot: a standard-capacity (byte-addressed) SD card holding a
// FAT16 image, plus the small FAT writer used to build that image and to copy games onto it.
#pragma once
#include <cstdint>
#include <string>
#include <vector>

// The card's bytes: the image file mapped into memory (only the parts in use are read, and
// writes go straight to the file), or a copy in memory where mapping isn't possible.
class CardImage {
public:
    CardImage() = default;
    CardImage(const CardImage&) = delete;
    CardImage& operator=(const CardImage&) = delete;
    ~CardImage() { close(); }

    // Opens the image file; a missing or empty one is made (sparse) of createBytes and
    // created is set: it then needs formatting.
    bool open(const std::string& path, uint64_t createBytes, bool& created, std::string& error);
    void close();
    bool sync();                       // writes changes back to the file
    const std::string& path() const { return m_path; }

    uint8_t* data() { return m_p; }
    const uint8_t* data() const { return m_p; }
    size_t size() const { return m_n; }
    bool empty() const { return m_n == 0; }
    uint8_t* begin() { return m_p; }
    uint8_t& operator[](size_t i) { return m_p[i]; }
    const uint8_t& operator[](size_t i) const { return m_p[i]; }

private:
    uint8_t* m_p = nullptr;
    size_t m_n = 0;
    bool m_mapped = false;
    uint8_t* m_heap = nullptr;         // a copy in memory, when the file couldn't be mapped
    std::string m_path;
};

class SdCard {
public:
    CardImage image;                   // the whole card, a multiple of 512 bytes
    bool dirty = false;               // written since it was loaded or saved

    bool present() const { return !image.empty(); }
    void reset();

    // A command; returns false when the card doesn't answer (the host sees a time-out).
    // resp gets 4 bytes for short responses or 16 for CID/CSD.
    bool command(int cmd, uint32_t arg, std::vector<uint8_t>& resp);
    // After a data command: bytes the card sends (reads) or wants (writes).
    std::vector<uint8_t> dataOut;     // card -> host
    uint32_t writeAddr = 0, writeLeft = 0;   // host -> card: where the next bytes go
    bool multiWrite = false, multiRead = false;
    uint32_t readAddr = 0;            // next block of an open-ended multiple-block read
    void writeData(const uint8_t* p, size_t n);
    void moreRead();                  // refill dataOut for an open-ended read

private:
    enum State { IDLE, READY, IDENT, STBY, TRAN, DATA, RCV, PRG, DIS };
    State m_state = IDLE;
    bool m_app = false;
    uint16_t m_rca = 0;
    uint32_t m_blockLen = 512;
    uint32_t status() const;
    void csd(std::vector<uint8_t>& r) const;
    void cid(std::vector<uint8_t>& r) const;
};

// FAT16 image building: format a blank card and copy files onto it.
namespace fat {
// Formats a new, all-zero card image (MBR, one FAT16 partition).
void format(CardImage& img);
// Copies a file onto the card at an absolute path ("/PALM/Launcher/Game.prc"), making the
// folders it needs and replacing a file of that name. False if the card is full or not FAT16.
bool addFile(CardImage& img, const std::string& path, const std::vector<uint8_t>& data, std::string& error);
// Free bytes on the card (0 if it can't be read).
uint64_t freeBytes(CardImage& img);
// Copies every file and folder of one card onto another (a bigger one).
bool copyAll(CardImage& from, CardImage& to, std::string& error);
}
