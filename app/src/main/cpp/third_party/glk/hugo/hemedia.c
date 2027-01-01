/* PocketPlug: pictures and sounds of Hugo's resource files aren't shown or played. (The Hugo Engine's interface.)
 * SPDX-License-Identifier: BSD-2-Clause */
#define GRAPHICS_SUPPORTED
#define SOUND_SUPPORTED
#define SETTITLE_SUPPORTED
void hugo_setgametitle(char *t) { (void)t; }
int hugo_hasgraphics(void) { return 0; }
int hugo_displaypicture(HUGO_FILE infile, long reslen) { (void)reslen; fclose(infile); return false; }
int hugo_playmusic(HUGO_FILE infile, long reslen, char loop_flag) { (void)reslen; (void)loop_flag; fclose(infile); return false; }
int hugo_playsample(HUGO_FILE infile, long reslen, char loop_flag) { (void)reslen; (void)loop_flag; fclose(infile); return false; }
void hugo_musicvolume(int vol) { (void)vol; }
void hugo_samplevolume(int vol) { (void)vol; }
void hugo_stopmusic(void) {}
void hugo_stopsample(void) {}
