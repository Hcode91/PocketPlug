// PocketPlug - makes a hard disk from FreeBSD 4's second disc
// SPDX-License-Identifier: GPL-3.0-or-later
//
// Disc 2 of FreeBSD 4 is a whole system that runs from the CD, for repairs. Its files go onto a hard disk of their own here (a PC
// disk with one FreeBSD slice and a Fast File System, as FreeBSD's own installer makes them), set up to start by themselves.
#pragma once
#include <atomic>
#include <string>

// Returns "" or what went wrong. The disk is a sparse file. done counts to 100.
std::string freebsdDisk(const std::string& iso, const std::string& out, std::atomic<int>& done);
