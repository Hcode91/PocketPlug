/* PocketPlug: what DtCyber runs on instead of a desktop: its disks, its console and its start and stop.
   SPDX-License-Identifier: GPL-3.0-only */
#ifndef POCKETPLUG_DTCYBER_HOST_H
#define POCKETPLUG_DTCYBER_HOST_H
#include <stdio.h>
#ifdef __cplusplus
extern "C" {
#endif
/* runs the system kept in dir (see host.c); returns only if it can't start */
int  hostRun(const char *dir, int port);
/* asks the running system to stop and keep its disks */
void hostStop(void);
FILE *hostDiskOpen(const char *name);
void hostFinish(void);
int  dtcyberMain(int argc, char **argv);
#ifdef __cplusplus
}
#endif
#endif
