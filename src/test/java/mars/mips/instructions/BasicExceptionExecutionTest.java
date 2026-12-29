package mars.mips.instructions;

import mars.ProcessingException;
import mars.util.Cpu;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static mars.util.Cpu.Cp0.BADVADDR;
import static mars.util.Cpu.Cp0.CAUSE;
import static mars.util.Cpu.Cp0.EPC;
import static mars.util.Cpu.Cp0.STATUS;
import static mars.util.Cpu.Gpr.$t1;
import static mars.util.Cpu.Gpr.$t2;
import static mars.util.Cpu.Gpr.$zero;
import static mars.util.Cpu.Special.PC;
import static mars.util.InstructionSimulator.simulate;
import static mars.util.StateAssertions.assertRegister;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Instructions that raise or return from an exception, and the registers of coprocessor 0.
 * PC already points to the next instruction during the execution, EPC is the address of the instruction itself.
 */
class BasicExceptionExecutionTest {

    // Cause register: ExcCode (bits 6..2) and two bits that are always 0; all higher bits are 0 here
    private static final int CAUSE_BREAKPOINT = 0b01001_00; // Bp, 9
    private static final int CAUSE_TRAP = 0b01101_00; // Tr, 13
    private static final int CAUSE_LOAD_ADDRESS = 0b00100_00; // AdEL, 4
    // the same with BD (bit 31), for an instruction in a delay slot
    private static final int CAUSE_BREAKPOINT_IN_A_DELAY_SLOT = 0b1_000000000000000000000000_01001_00; // Bp, 9

    // Status register as after the reset, only EXL is set by the exception: IM, 0, UM, 0, ERL, EXL, IE
    private static final int STATUS_WITH_EXL = 0b11111111_000_1_0_0_1_1;

    private final Cpu cpu = new Cpu();

    @BeforeEach
    void reset() {
        cpu.reset();
        cpu.fillRegisters(0xDEAD_BEEF);
    }

    @Test
    void breakRaisesAnException() {
        cpu.setRegister(PC, 0x00400008);
        assertThrows(ProcessingException.class, () -> simulate("break"));
        assertRegister(CAUSE_BREAKPOINT, cpu, CAUSE);
        assertRegister(0x00400004, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
    }

    @Test
    void breakRaisesAnExceptionInADelaySlot() throws Exception {
        cpu.setRegister(PC, 0x00400008);
        cpu.setInDelaySlot();
        assertThrows(ProcessingException.class, () -> simulate("break"));
        assertRegister(CAUSE_BREAKPOINT_IN_A_DELAY_SLOT, cpu, CAUSE);
        assertRegister(0x00400000, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
    }

    // break has no operands: 20 bits of the instruction are free for the software, the processor ignores them
    @ParameterizedTest
    @ValueSource(ints = {
            0,      // all bits 0
            1048575 // all bits 1
    })
    void breakIgnoresTheFreeBits(int code) {
        cpu.setRegister(PC, 0x00400008);
        assertThrows(ProcessingException.class, () -> simulate("break", code));
        assertRegister(CAUSE_BREAKPOINT, cpu, CAUSE);
        assertRegister(0x00400004, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
    }

    @Test
    void mfc0() throws Exception {
        cpu.setRegister(BADVADDR, 0x12345678);
        simulate("mfc0", $t1.number, BADVADDR.number);
        assertRegister(0x12345678, cpu, $t1);
    }

    // EPC can be written, BadVAddr is read-only
    @Test
    void mtc0() throws Exception {
        cpu.setRegister($t1, 0x12345678);
        simulate("mtc0", $t1.number, EPC.number);
        assertRegister(0x12345678, cpu, EPC);
    }

    @Test
    void eretContinuesAtEpc() throws Exception {
        cpu.setRegister(EPC, 0x00400010);
        simulate("eret");
        assertRegister(0x00400010, cpu, PC);
    }

    // only EXL (bit 1) is cleared: once with all other bits 0, once with IM, UM and IE set
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x0002 | 0x0000",
            "0xff13 | 0xff11"
    })
    void eretClearsTheExceptionLevel(int before, int after) throws Exception {
        cpu.setRegister(STATUS, before);
        simulate("eret");
        assertRegister(after, cpu, STATUS);
    }

    // Every bit of the old ExcCode is set before. A bit that is not replaced shows only where the new ExcCode is 0:
    // Bp (01001) is 0 in the bits 1, 2 and 4, AdEL (00100) in the bits 0, 1, 3 and 4.

    @Test
    void breakReplacesTheOldCause() {
        cpu.setRegister(CAUSE, 0b11111_00);
        assertThrows(ProcessingException.class, () -> simulate("break"));
        assertRegister(CAUSE_BREAKPOINT, cpu, CAUSE);
    }

    // lw from an address that is not aligned
    @Test
    void addressErrorReplacesTheOldCause() {
        cpu.setRegister($t2, 0x10010002);
        cpu.setRegister(CAUSE, 0b11111_00);
        assertThrows(ProcessingException.class, () -> simulate("lw", $t1.number, 0, $t2.number));
        assertRegister(CAUSE_LOAD_ADDRESS, cpu, CAUSE);
    }

    // what every exception sets, shown with teq: it traps if both values are equal

    // BD is still set by an earlier exception
    @Test
    void exceptionOutsideOfADelaySlotClearsBd() {
        cpu.setRegister(CAUSE, 0b1_000000000000000000000000_01101_00);
        assertThrows(ProcessingException.class, () -> simulate("teq", $zero.number, $zero.number));
        assertRegister(CAUSE_TRAP, cpu, CAUSE);
    }

    // an exception in the handler: EPC still belongs to the program that the handler returns to
    @Test
    void exceptionInTheHandlerKeepsEpc() {
        cpu.setRegister(STATUS, STATUS_WITH_EXL);
        cpu.setRegister(EPC, 0x00400010);
        cpu.setRegister(PC, 0x80000188);
        assertThrows(ProcessingException.class, () -> simulate("teq", $zero.number, $zero.number));
        assertRegister(0x00400010, cpu, EPC);
        assertRegister(CAUSE_TRAP, cpu, CAUSE);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
    }

    // BD belongs to EPC
    @Test
    void exceptionInTheHandlerDoesNotClearBd() {
        cpu.setRegister(STATUS, STATUS_WITH_EXL);
        cpu.setRegister(CAUSE, CAUSE_BREAKPOINT_IN_A_DELAY_SLOT);
        assertThrows(ProcessingException.class, () -> simulate("teq", $zero.number, $zero.number));
        assertRegister(0b1_000000000000000000000000_01101_00, cpu, CAUSE);
    }

    // BD belongs to EPC
    @Test
    void exceptionInADelaySlotOfTheHandlerDoesNotSetBd() {
        cpu.setRegister(STATUS, STATUS_WITH_EXL);
        cpu.setInDelaySlot();
        assertThrows(ProcessingException.class, () -> simulate("teq", $zero.number, $zero.number));
        assertRegister(CAUSE_TRAP, cpu, CAUSE);
    }
}