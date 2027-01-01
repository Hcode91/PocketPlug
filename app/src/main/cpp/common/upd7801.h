// PocketPlug - NEC uPD7801 and uPD78C06 processors
// SPDX-License-Identifier: BSD-3-Clause
//
// Cut down by a script from MAME's cpu/upd7810 (0.264 and later; BSD-3-Clause, copyright-holders Juergen Buchmueller):
// only the instructions and peripherals of these two. Used by the Epoch Super Cassette Vision and Game Pocket Computer.
#pragma once
#include <cstddef>
#include <cstdint>
#include <functional>

class Upd7801 {
public:
	enum Kind { K7801, K78C06 };
	enum { UPD7810_INTF1 = 0, UPD7810_INTF2 = 1, UPD7810_INTF0 = 2, INPUT_LINE_NMI = 32 };
	explicit Upd7801(Kind k) : m_kind(k) { setup(); }

	std::function<uint8_t(uint16_t)> rd;
	std::function<void(uint16_t, uint8_t)> wr;
	std::function<uint8_t(uint8_t)> m_pa_in_cb, m_pb_in_cb, m_pc_in_cb, m_pd_in_cb, m_pf_in_cb;		// with the bits that are inputs
	std::function<void(uint8_t)> m_pa_out_cb = [](uint8_t) {}, m_pb_out_cb = m_pa_out_cb, m_pc_out_cb = m_pa_out_cb, m_pd_out_cb = m_pa_out_cb, m_pf_out_cb = m_pa_out_cb;
	std::function<void(int)> m_to_func = [](int) {};
	void pullups(int port, uint8_t v) { (port == 0 ? m_pa_pullups : port == 1 ? m_pb_pullups : m_pc_pullups) = v; }

	void reset() { if (m_kind == K7801) device_reset_7801(); else device_reset_78c06(); }
	void line(int n, int state) { if (m_kind == K7801) execute_set_input_7801(n, state); else execute_set_input_7810(n, state); }
	// one instruction; its machine cycles (2 clocks each on the 7801, 4 on the 78C06)
	int step() { m_icount = 0; execute_run(); return -m_icount; }
	// everything a save state needs
	uint8_t* state() { return reinterpret_cast<uint8_t*>(&m_ppc); }
	size_t stateSize() const { return size_t(reinterpret_cast<const uint8_t*>(&m_icount) - reinterpret_cast<const uint8_t*>(&m_ppc)); }

private:
	// flags
	enum
	{
		CY = 0x01,
		F1 = 0x02,
		L0 = 0x04,
		L1 = 0x08,
		HC = 0x10,
		SK = 0x20,
		Z  = 0x40,
		F7 = 0x80
	};

	// IRR flags
	enum
	{
		INTFNMI = 0x0001,
		INTFT0  = 0x0002,
		INTFT1  = 0x0004,
		INTF1   = 0x0008,
		INTF2   = 0x0010,
		INTFE0  = 0x0020,
		INTFE1  = 0x0040,
		INTFEIN = 0x0080,
		INTFAD  = 0x0100,
		INTFSR  = 0x0200,
		INTFST  = 0x0400,
		INTER   = 0x0800,
		INTOV   = 0x1000,
		INTF0   = 0x2000
	};

	// ITF flags
	enum
	{
		INTAN4 = 0x0001,
		INTAN5 = 0x0002,
		INTAN6 = 0x0004,
		INTAN7 = 0x0008,
		INTSB  = 0x0010
	};
	union PAIR { struct { uint8_t l, h, h2, h3; } b; struct { uint16_t l, h; } w; uint32_t d; };
	using opcode_func = void (Upd7801::*)();
	struct opcode_s { opcode_func opfunc; uint8_t oplen, cycles, cycles_skip, mask_l0_l1; };
	void setup();
	void device_reset_7810(); void device_reset_7801(); void device_reset_78c06();
	void handle_timers_7801(int cycles); void handle_timers_78c06(int cycles);
	void handle_timers(int c) { if (m_kind == K7801) handle_timers_7801(c); else handle_timers_78c06(c); }
	uint8_t read_pc_7810(); uint8_t read_pc_7801(); uint8_t read_pc() { return m_kind == K7801 ? read_pc_7801() : read_pc_7810(); }
	void write_pc_7810(uint8_t data); void write_pc_7801(uint8_t data); void write_pc(uint8_t d) { if (m_kind == K7801) write_pc_7801(d); else write_pc_7810(d); }
	void upd7810_take_irq_7810(); void upd7810_take_irq_7801(); void upd7810_take_irq() { if (m_kind == K7801) upd7810_take_irq_7801(); else upd7810_take_irq_7810(); }
	void execute_set_input_7801(int irqline, int state); void execute_set_input_7810(int irqline, int state);
	void execute_run();
	uint8_t RP(int port); void WP(int port, uint8_t data);
	void write_smh(uint8_t data); void upd7810_to_output_change(int state); void upd7810_sio_output(); void upd7810_sio_input(); void update_sio(int cycles); void upd7810_write_TXB();
	void ACI_A_xx(), ACI_B_xx(), ACI_C_xx(), ACI_D_xx(), ACI_E_xx(), ACI_H_xx(), ACI_L_xx(), ACI_MKL_xx(), ACI_PA_xx(), ACI_PB_xx(), ACI_PC_xx(),
		ACI_V_xx(), ADCW_wa(), ADCX_B(), ADCX_D(), ADCX_Dm(), ADCX_Dp(), ADCX_H(), ADCX_Hm(), ADCX_Hp(), ADC_A_A(), ADC_A_B(), ADC_A_C(), ADC_A_D(),
		ADC_A_E(), ADC_A_H(), ADC_A_L(), ADC_A_V(), ADC_B_A(), ADC_C_A(), ADC_D_A(), ADC_E_A(), ADC_H_A(), ADC_L_A(), ADC_V_A(), ADDNCW_wa(), ADDNCX_B(),
		ADDNCX_D(), ADDNCX_Dm(), ADDNCX_Dp(), ADDNCX_H(), ADDNCX_Hm(), ADDNCX_Hp(), ADDNC_A_A(), ADDNC_A_B(), ADDNC_A_C(), ADDNC_A_D(), ADDNC_A_E(),
		ADDNC_A_H(), ADDNC_A_L(), ADDNC_A_V(), ADDNC_B_A(), ADDNC_C_A(), ADDNC_D_A(), ADDNC_E_A(), ADDNC_H_A(), ADDNC_L_A(), ADDNC_V_A(), ADDW_wa(),
		ADDX_B(), ADDX_D(), ADDX_Dm(), ADDX_Dp(), ADDX_H(), ADDX_Hm(), ADDX_Hp(), ADD_A_A(), ADD_A_B(), ADD_A_C(), ADD_A_D(), ADD_A_E(), ADD_A_H(),
		ADD_A_L(), ADD_A_V(), ADD_B_A(), ADD_C_A(), ADD_D_A(), ADD_E_A(), ADD_H_A(), ADD_L_A(), ADD_V_A(), ADINC_A_xx(), ADINC_B_xx(), ADINC_C_xx(),
		ADINC_D_xx(), ADINC_E_xx(), ADINC_H_xx(), ADINC_L_xx(), ADINC_MKL_xx(), ADINC_PA_xx(), ADINC_PB_xx(), ADINC_PC_xx(), ADINC_V_xx(), ADI_A_xx(),
		ADI_B_xx(), ADI_C_xx(), ADI_D_xx(), ADI_E_xx(), ADI_H_xx(), ADI_L_xx(), ADI_MKL_xx(), ADI_PA_xx(), ADI_PB_xx(), ADI_PC_xx(), ADI_V_xx(), ANAW_wa(),
		ANAX_B(), ANAX_D(), ANAX_Dm(), ANAX_Dp(), ANAX_H(), ANAX_Hm(), ANAX_Hp(), ANA_A_A(), ANA_A_B(), ANA_A_C(), ANA_A_D(), ANA_A_E(), ANA_A_H(),
		ANA_A_L(), ANA_A_V(), ANA_B_A(), ANA_C_A(), ANA_D_A(), ANA_E_A(), ANA_H_A(), ANA_L_A(), ANA_V_A(), ANIW_wa_xx(), ANI_A_xx(), ANI_B_xx(),
		ANI_C_xx(), ANI_D_xx(), ANI_E_xx(), ANI_H_xx(), ANI_L_xx(), ANI_MKL_xx(), ANI_PA_xx(), ANI_PB_xx(), ANI_PC_xx(), ANI_V_xx(), BIT_0_wa(),
		BIT_1_wa(), BIT_2_wa(), BIT_3_wa(), BIT_4_wa(), BIT_5_wa(), BIT_6_wa(), BIT_7_wa(), BLOCK(), CALB(), CALF(), CALL_w(), CALT_7801(), CLC(), DAA(),
		DCRW_wa(), DCR_A(), DCR_B(), DCR_C(), DCX_BC(), DCX_DE(), DCX_HL(), DCX_SP(), DI(), EI(), EQAW_wa(), EQAX_B(), EQAX_D(), EQAX_Dm(), EQAX_Dp(),
		EQAX_H(), EQAX_Hm(), EQAX_Hp(), EQA_A_A(), EQA_A_B(), EQA_A_C(), EQA_A_D(), EQA_A_E(), EQA_A_H(), EQA_A_L(), EQA_A_V(), EQA_B_A(), EQA_C_A(),
		EQA_D_A(), EQA_E_A(), EQA_H_A(), EQA_L_A(), EQA_V_A(), EQIW_wa_xx(), EQI_A_xx(), EQI_B_xx(), EQI_C_xx(), EQI_D_xx(), EQI_E_xx(), EQI_H_xx(),
		EQI_L_xx(), EQI_MKL_xx(), EQI_PA_xx(), EQI_PB_xx(), EQI_PC_xx(), EQI_V_xx(), EXA(), EXX(), GTAW_wa(), GTAX_B(), GTAX_D(), GTAX_Dm(), GTAX_Dp(),
		GTAX_H(), GTAX_Hm(), GTAX_Hp(), GTA_A_A(), GTA_A_B(), GTA_A_C(), GTA_A_D(), GTA_A_E(), GTA_A_H(), GTA_A_L(), GTA_A_V(), GTA_B_A(), GTA_C_A(),
		GTA_D_A(), GTA_E_A(), GTA_H_A(), GTA_L_A(), GTA_V_A(), GTIW_wa_xx(), GTI_A_xx(), GTI_B_xx(), GTI_C_xx(), GTI_D_xx(), GTI_E_xx(), GTI_H_xx(),
		GTI_L_xx(), GTI_MKL_xx(), GTI_PA_xx(), GTI_PB_xx(), GTI_PC_xx(), GTI_V_xx(), HLT(), IN(), INRW_wa(), INR_A(), INR_B(), INR_C(), INX_BC(), INX_DE(),
		INX_HL(), INX_SP(), JB(), JMP_w(), JR(), JRE(), LBCD_w(), LDAW_wa(), LDAX_B(), LDAX_D(), LDAX_Dm(), LDAX_Dp(), LDAX_H(), LDAX_Hm(), LDAX_Hp(),
		LDED_w(), LHLD_w(), LSPD_w(), LTAW_wa(), LTAX_B(), LTAX_D(), LTAX_Dm(), LTAX_Dp(), LTAX_H(), LTAX_Hm(), LTAX_Hp(), LTA_A_A(), LTA_A_B(), LTA_A_C(),
		LTA_A_D(), LTA_A_E(), LTA_A_H(), LTA_A_L(), LTA_A_V(), LTA_B_A(), LTA_C_A(), LTA_D_A(), LTA_E_A(), LTA_H_A(), LTA_L_A(), LTA_V_A(), LTIW_wa_xx(),
		LTI_A_xx(), LTI_B_xx(), LTI_C_xx(), LTI_D_xx(), LTI_E_xx(), LTI_H_xx(), LTI_L_xx(), LTI_MKL_xx(), LTI_PA_xx(), LTI_PB_xx(), LTI_PC_xx(),
		LTI_V_xx(), LXI_B_w(), LXI_D_w(), LXI_H_w(), LXI_S_w(), MOV_A_B(), MOV_A_C(), MOV_A_D(), MOV_A_E(), MOV_A_H(), MOV_A_L(), MOV_A_MKL(), MOV_A_PA(),
		MOV_A_PB(), MOV_A_PC(), MOV_A_S(), MOV_A_w(), MOV_B_A(), MOV_B_w(), MOV_C_A(), MOV_C_w(), MOV_D_A(), MOV_D_w(), MOV_E_A(), MOV_E_w(), MOV_H_A(),
		MOV_H_w(), MOV_L_A(), MOV_L_w(), MOV_MB_A(), MOV_MC_A(), MOV_MC_A_7801(), MOV_MKL_A(), MOV_PA_A(), MOV_PB_A(), MOV_PC_A(), MOV_S_A(), MOV_TM0_A(),
		MOV_TM1_A(), MOV_TMM_A(), MOV_V_w(), MOV_w_A(), MOV_w_B(), MOV_w_C(), MOV_w_D(), MOV_w_E(), MOV_w_H(), MOV_w_L(), MOV_w_V(), MVIW_wa_xx(),
		MVIX_BC_xx(), MVIX_DE_xx(), MVIX_HL_xx(), MVI_A_xx(), MVI_B_xx(), MVI_C_xx(), MVI_D_xx(), MVI_E_xx(), MVI_H_xx(), MVI_L_xx(), MVI_V_xx(),
		NEAW_wa(), NEAX_B(), NEAX_D(), NEAX_Dm(), NEAX_Dp(), NEAX_H(), NEAX_Hm(), NEAX_Hp(), NEA_A_A(), NEA_A_B(), NEA_A_C(), NEA_A_D(), NEA_A_E(),
		NEA_A_H(), NEA_A_L(), NEA_A_V(), NEA_B_A(), NEA_C_A(), NEA_D_A(), NEA_E_A(), NEA_H_A(), NEA_L_A(), NEA_V_A(), NEIW_wa_xx(), NEI_A_xx(), NEI_B_xx(),
		NEI_C_xx(), NEI_D_xx(), NEI_E_xx(), NEI_H_xx(), NEI_L_xx(), NEI_MKL_xx(), NEI_PA_xx(), NEI_PB_xx(), NEI_PC_xx(), NEI_V_xx(), NOP(), OFFAW_wa(),
		OFFAX_B(), OFFAX_D(), OFFAX_Dm(), OFFAX_Dp(), OFFAX_H(), OFFAX_Hm(), OFFAX_Hp(), OFFA_A_A(), OFFA_A_B(), OFFA_A_C(), OFFA_A_D(), OFFA_A_E(),
		OFFA_A_H(), OFFA_A_L(), OFFA_A_V(), OFFIW_wa_xx(), OFFI_A_xx(), OFFI_B_xx(), OFFI_C_xx(), OFFI_D_xx(), OFFI_E_xx(), OFFI_H_xx(), OFFI_L_xx(),
		OFFI_MKL_xx(), OFFI_PA_xx(), OFFI_PB_xx(), OFFI_PC_xx(), OFFI_V_xx(), ONAW_wa(), ONAX_B(), ONAX_D(), ONAX_Dm(), ONAX_Dp(), ONAX_H(), ONAX_Hm(),
		ONAX_Hp(), ONA_A_A(), ONA_A_B(), ONA_A_C(), ONA_A_D(), ONA_A_E(), ONA_A_H(), ONA_A_L(), ONA_A_V(), ONIW_wa_xx(), ONI_A_xx(), ONI_B_xx(),
		ONI_C_xx(), ONI_D_xx(), ONI_E_xx(), ONI_H_xx(), ONI_L_xx(), ONI_MKL_xx(), ONI_PA_xx(), ONI_PB_xx(), ONI_PC_xx(), ONI_V_xx(), ORAW_wa(), ORAX_B(),
		ORAX_D(), ORAX_Dm(), ORAX_Dp(), ORAX_H(), ORAX_Hm(), ORAX_Hp(), ORA_A_A(), ORA_A_B(), ORA_A_C(), ORA_A_D(), ORA_A_E(), ORA_A_H(), ORA_A_L(),
		ORA_A_V(), ORA_B_A(), ORA_C_A(), ORA_D_A(), ORA_E_A(), ORA_H_A(), ORA_L_A(), ORA_V_A(), ORIW_wa_xx(), ORI_A_xx(), ORI_B_xx(), ORI_C_xx(),
		ORI_D_xx(), ORI_E_xx(), ORI_H_xx(), ORI_L_xx(), ORI_MKL_xx(), ORI_PA_xx(), ORI_PB_xx(), ORI_PC_xx(), ORI_V_xx(), OUT(), PEN(), PER(), PEX(),
		POP_BC(), POP_DE(), POP_HL(), POP_VA(), PRE_48(), PRE_4C(), PRE_4D(), PRE_60(), PRE_64(), PRE_70(), PRE_74(), PUSH_BC(), PUSH_DE(), PUSH_HL(),
		PUSH_VA(), RET(), RETI(), RETS(), RLD(), RLL_A(), RLL_C(), RLR_A(), RLR_C(), RRD(), SBBW_wa(), SBBX_B(), SBBX_D(), SBBX_Dm(), SBBX_Dp(), SBBX_H(),
		SBBX_Hm(), SBBX_Hp(), SBB_A_A(), SBB_A_B(), SBB_A_C(), SBB_A_D(), SBB_A_E(), SBB_A_H(), SBB_A_L(), SBB_A_V(), SBB_B_A(), SBB_C_A(), SBB_D_A(),
		SBB_E_A(), SBB_H_A(), SBB_L_A(), SBB_V_A(), SBCD_w(), SBI_A_xx(), SBI_B_xx(), SBI_C_xx(), SBI_D_xx(), SBI_E_xx(), SBI_H_xx(), SBI_L_xx(),
		SBI_MKL_xx(), SBI_PA_xx(), SBI_PB_xx(), SBI_PC_xx(), SBI_V_xx(), SDED_w(), SHLD_w(), SIO(), SKIT_F0(), SKIT_F1(), SKIT_F2(), SKIT_FST(),
		SKIT_FT0(), SKNIT_F0(), SKNIT_F1(), SKNIT_F2(), SKNIT_FST(), SKNIT_FT0(), SKN_CY(), SKN_Z(), SK_CY(), SK_Z(), SLL_A(), SLL_C(), SLR_A(), SLR_C(),
		SOFTI(), SSPD_w(), STAW_wa(), STAX_B(), STAX_D(), STAX_Dm(), STAX_Dp(), STAX_H(), STAX_Hm(), STAX_Hp(), STC(), STM(), STM_7801(), SUBNBW_wa(),
		SUBNBX_B(), SUBNBX_D(), SUBNBX_Dm(), SUBNBX_Dp(), SUBNBX_H(), SUBNBX_Hm(), SUBNBX_Hp(), SUBNB_A_A(), SUBNB_A_B(), SUBNB_A_C(), SUBNB_A_D(),
		SUBNB_A_E(), SUBNB_A_H(), SUBNB_A_L(), SUBNB_A_V(), SUBNB_B_A(), SUBNB_C_A(), SUBNB_D_A(), SUBNB_E_A(), SUBNB_H_A(), SUBNB_L_A(), SUBNB_V_A(),
		SUBW_wa(), SUBX_B(), SUBX_D(), SUBX_Dm(), SUBX_Dp(), SUBX_H(), SUBX_Hm(), SUBX_Hp(), SUB_A_A(), SUB_A_B(), SUB_A_C(), SUB_A_D(), SUB_A_E(),
		SUB_A_H(), SUB_A_L(), SUB_A_V(), SUB_B_A(), SUB_C_A(), SUB_D_A(), SUB_E_A(), SUB_H_A(), SUB_L_A(), SUB_V_A(), SUINB_A_xx(), SUINB_B_xx(),
		SUINB_C_xx(), SUINB_D_xx(), SUINB_E_xx(), SUINB_H_xx(), SUINB_L_xx(), SUINB_MKL_xx(), SUINB_PA_xx(), SUINB_PB_xx(), SUINB_PC_xx(), SUINB_V_xx(),
		SUI_A_xx(), SUI_B_xx(), SUI_C_xx(), SUI_D_xx(), SUI_E_xx(), SUI_H_xx(), SUI_L_xx(), SUI_MKL_xx(), SUI_PA_xx(), SUI_PB_xx(), SUI_PC_xx(),
		SUI_V_xx(), TABLE(), XRAW_wa(), XRAX_B(), XRAX_D(), XRAX_Dm(), XRAX_Dp(), XRAX_H(), XRAX_Hm(), XRAX_Hp(), XRA_A_A(), XRA_A_B(), XRA_A_C(),
		XRA_A_D(), XRA_A_E(), XRA_A_H(), XRA_A_L(), XRA_A_V(), XRA_B_A(), XRA_C_A(), XRA_D_A(), XRA_E_A(), XRA_H_A(), XRA_L_A(), XRA_V_A(), XRI_A_xx(),
		XRI_B_xx(), XRI_C_xx(), XRI_D_xx(), XRI_E_xx(), XRI_H_xx(), XRI_L_xx(), XRI_MKL_xx(), XRI_PA_xx(), XRI_PB_xx(), XRI_PC_xx(), XRI_V_xx(), illegal(),
		illegal2();
	static const opcode_s s_op48_7801[256];
	static const opcode_s s_op4C_7801[256];
	static const opcode_s s_op4D_7801[256];
	static const opcode_s s_op60_7801[256];
	static const opcode_s s_op64_7801[256];
	static const opcode_s s_op70_7801[256];
	static const opcode_s s_op74_7801[256];
	static const opcode_s s_opXX_7801[256];
	static const opcode_s s_op48_78c06[256];
	static const opcode_s s_op4C_78c06[256];
	static const opcode_s s_op4D_78c06[256];
	static const opcode_s s_op60_78c06[256];
	static const opcode_s s_op64_78c06[256];
	static const opcode_s s_op70_78c06[256];
	static const opcode_s s_op74_78c06[256];
	static const opcode_s s_opXX_78c06[256];

	PAIR    m_ppc;    /* previous program counter */
	PAIR    m_pc;     /* program counter */
	PAIR    m_sp;     /* stack pointer */
	uint8_t   m_op;     /* opcode */
	uint8_t   m_op2;    /* opcode part 2 */
	uint8_t   m_iff;    /* interrupt enable flip flop */
	uint8_t   m_iff_pending;
	uint8_t   m_psw;    /* processor status word */
	PAIR    m_ea;     /* extended accumulator */
	PAIR    m_va;     /* accumulator + vector register */
	PAIR    m_bc;     /* 8bit B and C registers / 16bit BC register */
	PAIR    m_de;     /* 8bit D and E registers / 16bit DE register */
	PAIR    m_hl;     /* 8bit H and L registers / 16bit HL register */
	PAIR    m_ea2;    /* alternate register set */
	PAIR    m_va2;
	PAIR    m_bc2;
	PAIR    m_de2;
	PAIR    m_hl2;
	PAIR    m_cnt;    /* 8 bit timer counter */
	PAIR    m_tm;     /* 8 bit timer 0/1 comparator inputs */
	PAIR    m_ecnt;   /* timer counter register / capture register */
	PAIR    m_etm;    /* timer 0/1 comparator inputs */
	uint8_t   m_ma;     /* port A input or output mask */
	uint8_t   m_mb;     /* port B input or output mask */
	uint8_t   m_mcc;    /* port C control/port select */
	uint8_t   m_mc;     /* port C input or output mask */
	uint8_t   m_mm;     /* memory mapping */
	uint8_t   m_mf;     /* port F input or output mask */
	uint8_t   m_mt;     /* port T input threshold level */
	uint8_t   m_tmm;    /* timer 0 and timer 1 operating parameters */
	uint8_t   m_etmm;   /* 16-bit multifunction timer/event counter */
	uint8_t   m_eom;    /* 16-bit timer/event counter output control */
	uint8_t   m_sml;    /* serial interface parameters low */
	uint8_t   m_smh;    /* -"- high */
	uint8_t   m_panm;   /* previous analog to digital converter operating parameters */
	uint8_t   m_anm;    /* analog to digital converter operating parameters */
	uint8_t   m_mkl;    /* interrupt mask low */
	uint8_t   m_mkh;    /* -"- high */
	uint8_t   m_zcm;    /* bias circuitry for ac zero-cross detection */
	uint8_t   m_pa_in;  /* port A,B,C,D,F inputs */
	uint8_t   m_pb_in;
	uint8_t   m_pc_in;
	uint8_t   m_pd_in;
	uint8_t   m_pf_in;
	uint8_t   m_pa_out; /* port A,B,C,D,F outputs */
	uint8_t   m_pb_out;
	uint8_t   m_pc_out;
	uint8_t   m_pd_out;
	uint8_t   m_pf_out;
	uint8_t   m_pa_pullups;
	uint8_t   m_pb_pullups;
	uint8_t   m_pc_pullups;
	uint8_t   m_pd_pullups;
	uint8_t   m_pf_pullups;
	uint8_t   m_cr[4];  /* analog digital conversion registers */
	uint8_t   m_txb;    /* transmitter buffer */
	uint8_t   m_rxb;    /* receiver buffer */
	uint8_t   m_txd;    /* port C control line states */
	uint8_t   m_rxd;
	uint8_t   m_sck;
	uint8_t   m_ti;
	uint8_t   m_to;
	uint8_t   m_ci;
	uint8_t   m_lv0;    /* level flip flop for co0 */
	uint8_t   m_lv1;    /* level flip flop for co1 */
	uint8_t   m_co0;
	uint8_t   m_co1;
	uint16_t  m_irr;    /* interrupt request register */
	uint16_t  m_itf;    /* interrupt test flag register */
	int     m_nmi;    /* keep track of current nmi state. Needed for 7810 irq checking. */
	int     m_int1;   /* keep track of current int1 state. Needed for irq checking. */
	int     m_int2;   /* keep track to current int2 state. Needed for irq checking. */
	uint8_t m_halt;

	/* internal helper variables */
	uint16_t  m_txs;    /* transmitter shift register */
	uint16_t  m_rxs;    /* receiver shift register */
	uint8_t   m_txcnt;  /* transmitter shift register bit count */
	uint8_t   m_rxcnt;  /* receiver shift register bit count */
	uint8_t   m_txbuf;  /* transmitter buffer was written */
	int32_t   m_ovc0;   /* overflow counter for timer 0 (for clock div 12/384) */
	int32_t   m_ovc1;   /* overflow counter for timer 0 (for clock div 12/384) */
	int32_t   m_ovce;   /* overflow counter for ecnt */
	int32_t   m_ovcf;   /* overflow counter for fixed clock div 3 mode */
	int32_t   m_ovcs;   /* overflow counter for serial I/O */
	uint8_t   m_edges;  /* rising/falling edge flag for serial I/O */
	uint16_t  m_adcnt;  /* A/D converter cycle count */
	uint8_t   m_adtot;  /* A/D converter total cycles per conversion */
	uint8_t   m_tmpcr;  /* temporary analog digital conversion register */
	int     m_shdone; /* A/D converter sample and hold done */
	int     m_adout;  /* currently selected A/D converter output register */
	int     m_adin;   /* currently selected A/D converter input */
	int     m_adrange;/* in scan mode, A/D converter range (AN0-AN3 or AN4-AN7) */

	int m_icount = 0;
	const Kind m_kind;
	const opcode_s *m_opXX, *m_op48, *m_op4C, *m_op4D, *m_op60, *m_op64, *m_op70, *m_op74;
	struct Bus { const Upd7801* c; uint8_t read_byte(uint32_t a) const { return c->rd(uint16_t(a)); } void write_byte(uint32_t a, uint8_t d) const { c->wr(uint16_t(a), d); } };
	Bus m_opcodes { this }, m_program { this }, m_io { this };
};
