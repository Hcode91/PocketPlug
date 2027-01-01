// PocketPlug - the class of the cores on VICE, included by c64.h and pet.h once for each
// SPDX-License-Identifier: GPL-2.0-or-later

class VICE_CORE : public Core {
public:
    VICE_CORE(int model = 0);
    ~VICE_CORE() override;
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return kW; }
    int frameHeight() const override { return kH; }
    double refreshRate() const override { return m_fps; }
    int sampleRate() const override { return 48000; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override { m_inputs = pressed; }
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void mediaEject(int drive) override;
    int mediaActivity() override;      // bit 0 drive, 1 tape turning, 2 loading at full speed, 3 tape in, 4-6 its key, 8-17 its counter, 18 the 80-column picture, 19 C64 mode
    void memory(std::vector<MemRegion>& out) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    static bool env(unsigned cmd, void* data);
    static void video(const void* data, unsigned width, unsigned height, size_t pitch);
    static size_t audioBatch(const int16_t* data, size_t frames);
    static void audioSample(int16_t l, int16_t r);
    static void inputPoll();
    static int16_t inputState(unsigned port, unsigned device, unsigned index, unsigned id);

    static constexpr int kW = VICE_W, kH = VICE_H;

private:
    bool start(std::string& error);
    void opt(const char* key, const char* value);
    void applyKeys();
    void pickDrive(const std::string& path);

    struct Key { int held = 0; bool up = false; };
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio;
    std::vector<int> m_keys;           // queued key events: code | 0x100 when down
    std::map<int, Key> m_down;         // keys held, for how many frames
    std::map<std::string, std::string> m_opts;
    uint32_t m_inputs = 0;
    int m_drives = 0;                  // drives whose ROMs are there: 1 = 1541, 2 = 1571, 4 = 1581, 8 = 1551, 16 = 4040, 32 = 8050
    bool m_loaded = false, m_started = false, m_rgb565 = true, m_changed = false, m_ntsc = false, m_quick = true, m_warp = false;
    double m_fps = 50.125;
    int m_mode80 = -1;                 // C128: the computer's own 40/80 flag, as last seen
    bool m_show80 = false, m_key80 = false, m_kernalUp = false, m_vic80 = false;   // the picture shown, the 40/80 key
    int m_vicOff = 0;                  // frames the 40-column picture has been off
    std::string m_dir, m_save, m_game;
    int m_model = 0, m_driveType = 0;  // Commodore 16 / Plus/4, PET: which one; the drive asked for
};
