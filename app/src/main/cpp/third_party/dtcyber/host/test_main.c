/* PocketPlug: the same host on a desktop, for tests: test_main <dir> <port>; SIGTERM stops it */
#include "host.h"
#include <signal.h>
#include <stdlib.h>
static void term(int s) { (void)s; hostStop(); }
int main(int argc, char **argv) { if (argc < 3) return 2; signal(SIGTERM, term); return hostRun(argv[1], atoi(argv[2])); }
