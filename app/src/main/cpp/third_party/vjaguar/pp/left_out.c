/* PocketPlug: pieces of Virtual Jaguar that aren't built in: pictures taken out of and put into games, and CDs as .chd.
 * SPDX-License-Identifier: GPL-3.0-or-later */
#include "texdump.h"
#include "texreplace.h"
int texDumpEnabled = 0, texReplaceEnabled = 0;
void TexDumpSetEnabled(int on) { (void)on; }
void TexDumpSet16bppMode(int mode) { (void)mode; }
void TexDumpSetBasePath(const char* d) { (void)d; }
void TexDumpFrame(void) {}
void TexDumpLaunch(void) {}
void TexDumpShutdown(void) {}
void TexReplaceSetEnabled(int on) { (void)on; }
void TexReplaceSetBasePath(const char* d) { (void)d; }
void TexReplaceContentLoaded(void) {}
int TexReplacePackAvailable(void) { return 0; }
int TexReplaceHasEntries(void) { return 0; }
int TexReplacePreBlit(void) { return 0; }
void TexReplacePostBlit(void) {}
void TexReplaceReload(void) {}
void TexReplaceShutdown(void) {}
