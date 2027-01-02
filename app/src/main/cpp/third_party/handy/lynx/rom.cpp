//
// Copyright (c) 2004 K. Wilkins
//
// This software is provided 'as-is', without any express or implied warranty.
// In no event will the authors be held liable for any damages arising from
// the use of this software.
//
// Permission is granted to anyone to use this software for any purpose,
// including commercial applications, and to alter it and redistribute it
// freely, subject to the following restrictions:
//
// 1. The origin of this software must not be misrepresented; you must not
//    claim that you wrote the original software. If you use this software
//    in a product, an acknowledgment in the product documentation would be
//    appreciated but is not required.
//
// 2. Altered source versions must be plainly marked as such, and must not
//    be misrepresented as being the original software.
//
// 3. This notice may not be removed or altered from any source distribution.
//

//////////////////////////////////////////////////////////////////////////////
//                       Handy - An Atari Lynx Emulator                     //
//                          Copyright (c) 1996,1997                         //
//                                 K. Wilkins                               //
//////////////////////////////////////////////////////////////////////////////
// ROM emulation class                                                      //
//////////////////////////////////////////////////////////////////////////////
//                                                                          //
// This class emulates the system ROM (512B), the interface is pretty       //
// simple: constructor, reset, peek, poke.                                  //
//                                                                          //
//    K. Wilkins                                                            //
// August 1997                                                              //
//                                                                          //
//////////////////////////////////////////////////////////////////////////////
// Revision History:                                                        //
// -----------------                                                        //
//                                                                          //
// 01Aug1997 KW Document header added & class documented.                   //
//                                                                          //
//////////////////////////////////////////////////////////////////////////////

#define ROM_CPP

#include <stdlib.h>
#include <string.h>
#include "system.h"
#include "scrc32.h"
#include <string/stdstring.h>
#include <streams/file_stream.h>
#include "rom.h"
#include "handy.h"

extern "C" const unsigned char *pp_handy_boot(void);

static void initialise_rom_data(UBYTE *rom_data)
{
   unsigned i;

   // Initialise ROM
   for(i = 0; i < ROM_SIZE; i++)
      rom_data[i] = DEFAULT_ROM_CONTENTS;

   // actually not part of Boot ROM but uninitialized otherwise
   // Reset Vector etc
   rom_data[0x1F8] = 0x00;
   rom_data[0x1F9] = 0x80;
   rom_data[0x1FA] = 0x00;
   rom_data[0x1FB] = 0x30;
   rom_data[0x1FC] = 0x80;
   rom_data[0x1FD] = 0xFF;
   rom_data[0x1FE] = 0x80;
   rom_data[0x1FF] = 0xFF;
}

CRom::CRom(const char *romfile, bool useEmu)
{
   ULONG crc    = 0;
   mWriteEnable = FALSE;
   mValid       = TRUE;
   Reset();

   initialise_rom_data(mRomData);

   /* PocketPlug: the user's own file, as the app read it */
   const unsigned char *boot = pp_handy_boot();
   if (useEmu || !boot)
      mValid = FALSE;
   else
   {
      memcpy(mRomData, boot, ROM_SIZE);
      crc = crc32(crc, mRomData, ROM_SIZE);
      (void)crc;
   }
}

// Nothing to do here
void CRom::Reset(void) { }

bool CRom::ContextLoad(LSS_FILE *fp)
{
   char teststr[100]="XXXXXXXXXXXXXXXXX";
   if(!lss_read(teststr,sizeof(char),17,fp))
      return 0;
   if(strcmp(teststr,"CRom::ContextSave")!=0)
      return 0;
   if(!lss_read(mRomData,sizeof(UBYTE),ROM_SIZE,fp))
      return 0;
   return 1;
}


//END OF FILE
