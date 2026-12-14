// PocketPlug: LoopyMSE's printer hooks without the image writer. The slow motor-move routine
// is still skipped, and printing a sticker answers "no seal cartridge" so the game carries on.
// Changed from LoopyMSE (GPL-3.0), src/printer/printer.cpp.
#include "printer.h"

#include "../core/sh2/sh2_bus.h"
#include "../core/sh2/sh2_local.h"

namespace Printer
{

constexpr static uint32_t ADDR_MOTOR_MOVE = 0x00001B76;
constexpr static uint32_t ADDR_MOTOR_MOVE_RETURN = 0x000015FA;
constexpr static uint32_t ADDR_PRINT = 0x000006D4;
constexpr static uint32_t ADDR_PRINT_RETURN = 0x00000FD2;

constexpr static int PRINT_STATUS_NO_SEAL_CART = 2;

using namespace SH2;

bool motor_move_hook(uint32_t addr)
{
	if (addr != ADDR_MOTOR_MOVE) return false;
	sh2.pc = ADDR_MOTOR_MOVE_RETURN;
	sh2.pipeline_valid = false;
	return true;
}

static bool print_hook(uint32_t addr)
{
	if (addr != ADDR_PRINT) return false;
	sh2.gpr[0] = PRINT_STATUS_NO_SEAL_CART;
	sh2.pc = ADDR_PRINT_RETURN;
	sh2.pipeline_valid = false;
	return false;
}

bool printer_hook(uint32_t addr) { return print_hook(addr); }

void initialize(Config::SystemInfo& config)
{
	(void)config;
	SH2::add_hook(ADDR_MOTOR_MOVE, &motor_move_hook);
	SH2::add_hook(ADDR_PRINT, &print_hook);
}

void shutdown()
{
	SH2::remove_hook(ADDR_MOTOR_MOVE);
	SH2::remove_hook(ADDR_PRINT);
}

}  // namespace Printer
