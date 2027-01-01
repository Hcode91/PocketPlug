//============================================================================
//
//   SSSS    tt          lll  lll
//  SS  SS   tt           ll   ll
//  SS     tttttt  eeee   ll   ll   aaaa
//   SSSS    tt   ee  ee  ll   ll      aa
//      SS   tt   eeeeee  ll   ll   aaaaa  --  "An Atari 2600 VCS Emulator"
//  SS  SS   tt   ee      ll   ll  aa  aa
//   SSSS     ttt  eeeee llll llll  aaaaa
//
// Copyright (c) 1995-2014 by Bradford W. Mott, Stephen Anthony
// and the Stella Team
//
// See the file "License.txt" for information on usage and redistribution of
// this file, and for a DISCLAIMER OF ALL WARRANTIES.
//
// $Id: CartCTYTunes.hxx 2838 2014-01-17 23:34:03Z stephena $
//============================================================================

#ifndef CARTRIDGECHETIRY_TUNES_HXX
#define CARTRIDGECHETIRY_TUNES_HXX

/**
  The following is the contents of the 'tunes.bin' file, which is used by
  the Chetiry bankswitch scheme for tunes data.  There are 7 4K chunks.
*/

#define CHETIRY_TUNES_SIZE 7 * 4096

static const uint8_t CartCTYTunes[CHETIRY_TUNES_SIZE] = { 0 };   // PocketPlug: the tunes belong to the game (Chetiry) and are left out; it plays without music

#endif
