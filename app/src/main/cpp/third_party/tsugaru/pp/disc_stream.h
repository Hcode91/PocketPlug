// PocketPlug - disc image data from a file or from the host program (used for CHD images)
// SPDX-License-Identifier: BSD-3-Clause
#pragma once
#include <fstream>
#include <istream>
#include <streambuf>
#include <string>
#include "cpputil.h"
#include "tsugaru_api.h"

const towns_host_files* TownsHostFiles();

class HostStreamBuf : public std::streambuf {
public:
    HostStreamBuf(const towns_host_files* h, const std::string& name) : m_h(h), m_name(name), m_size(h->size(h->ctx, name.c_str())) {}
protected:
    int_type underflow() override
    {
        if (gptr() < egptr()) return traits_type::to_int_type(*gptr());
        long long n = m_size - m_pos;
        if (n <= 0) return traits_type::eof();
        if (n > (long long)sizeof m_buf) n = sizeof m_buf;
        if (!m_h->read(m_h->ctx, m_name.c_str(), m_pos, (unsigned char*)m_buf, (int)n)) return traits_type::eof();
        m_pos += n;
        setg(m_buf, m_buf, m_buf + n);
        return traits_type::to_int_type(*gptr());
    }
    pos_type seekoff(off_type off, std::ios_base::seekdir dir, std::ios_base::openmode) override
    {
        long long at = m_pos - (egptr() - gptr());
        long long to = dir == std::ios_base::beg ? (long long)off : dir == std::ios_base::cur ? at + off : m_size + off;
        if (to < 0 || to > m_size) return pos_type(off_type(-1));
        m_pos = to;
        setg(m_buf, m_buf, m_buf);
        return pos_type(to);
    }
    pos_type seekpos(pos_type p, std::ios_base::openmode m) override { return seekoff(off_type(p), std::ios_base::beg, m); }
private:
    const towns_host_files* m_h;
    std::string m_name;
    long long m_size, m_pos = 0;
    char m_buf[2352 * 16];
};

class DiscStream : public std::istream {
public:
    DiscStream() : std::istream(nullptr) {}
    ~DiscStream() override { rdbuf(nullptr); delete m_host; }
    void open(const std::string& name, std::ios_base::openmode mode)
    {
        const towns_host_files* h = TownsHostFiles();
        if (h && h->size(h->ctx, name.c_str()) >= 0) { m_host = new HostStreamBuf(h, name); rdbuf(m_host); m_open = true; }
        else { m_open = m_file.open(name, mode | std::ios::in) != nullptr; rdbuf(&m_file); }
        if (!m_open) setstate(std::ios::failbit);
    }
    bool is_open() const { return m_open; }
    void close() { m_file.close(); }
private:
    std::filebuf m_file;
    HostStreamBuf* m_host = nullptr;
    bool m_open = false;
};

inline long long DiscFileSize(const std::string& name)
{
    const towns_host_files* h = TownsHostFiles();
    long long n = h ? h->size(h->ctx, name.c_str()) : -1;
    return n >= 0 ? n : cpputil::FileSize(name);
}
