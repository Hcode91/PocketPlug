/* PocketPlug: upstream has recorded drive noises here; each of these is one silent sample. */
#define SILENT { 'R','I','F','F',38,0,0,0,'W','A','V','E','f','m','t',' ',16,0,0,0,1,0,1,0,0x44,0xac,0,0,0x88,0x58,1,0,2,0,16,0,'d','a','t','a',2,0,0,0,0,0 }
static unsigned char drive_click_wav[] = SILENT, drive_snatch_wav[] = SILENT, drive_spin_wav[] = SILENT, drive_spinnd_wav[] = SILENT, drive_startup_wav[] = SILENT;
static unsigned int drive_click_wav_len = 46, drive_snatch_wav_len = 46, drive_spin_wav_len = 46, drive_spinnd_wav_len = 46, drive_startup_wav_len = 46;
