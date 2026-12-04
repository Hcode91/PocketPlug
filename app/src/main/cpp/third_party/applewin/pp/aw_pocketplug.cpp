// PocketPlug: a few direct calls into AppleWin for the Apple II core (cores/apple2), built with
// AppleWin's own flags. See aw_pocketplug.h.
// SPDX-License-Identifier: GPL-2.0-or-later

#include "StdAfx.h"
#include "Core.h"
#include "CardManager.h"
#include "Disk.h"
#include "Utilities.h"
#include "Memory.h"
#include "linux/keyboardbuffer.h"
#include "linux/paddle.h"
#include "aw_pocketplug.h"

namespace
{
    Disk2InterfaceCard *disk2()
    {
        return dynamic_cast<Disk2InterfaceCard *>(GetCardMgr().GetObj(SLOT6));
    }
}

bool aw_pp_insert(int drive, const char *path)
{
    Disk2InterfaceCard *card = disk2();
    if (!card || drive < 0 || drive > 1)
        return false;
    return card->InsertDisk(drive, path, IMAGE_USE_FILES_WRITE_PROTECT_STATUS, IMAGE_DONT_CREATE) == eIMAGE_ERROR_NONE;
}

void aw_pp_eject(int drive)
{
    Disk2InterfaceCard *card = disk2();
    if (card && drive >= 0 && drive <= 1)
        card->EjectDisk(drive);
}

int aw_pp_light()
{
    Disk2InterfaceCard *card = disk2();
    if (!card)
        return 0;
    Disk_Status_e d1 = DISK_STATUS_OFF, d2 = DISK_STATUS_OFF;
    card->GetLightStatus(&d1, &d2);
    return (d1 != DISK_STATUS_OFF ? 1 : 0) | (d2 != DISK_STATUS_OFF ? 2 : 0);
}

void aw_pp_key(unsigned char ch)
{
    addKeyToBuffer(ch);
}

void aw_pp_ctrl_reset()
{
    CtrlReset();
}

void aw_pp_apple_key(int solid, bool down)
{
    const int b = solid ? Paddle::ourSolidApple : Paddle::ourOpenApple;
    if (down)
        Paddle::setButtonPressed(b);
    else
        Paddle::setButtonReleased(b);
}

const unsigned char *aw_pp_bank(int bank)
{
    // memmain / memaux move when the machine is restarted, so ask each time (no flush: AppleWin's
    // retro_run already leaves them current at the end of a frame)
    return MemGetBankPtr(bank, false);
}
