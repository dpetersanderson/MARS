package mars.mips.instructions;

import mars.ProcessingException;
import mars.util.Cpu;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static mars.util.Cpu.Cp0.CAUSE;
import static mars.util.Cpu.Cp0.EPC;
import static mars.util.Cpu.Cp0.STATUS;
import static mars.util.Cpu.Gpr.$t1;
import static mars.util.Cpu.Gpr.$t2;
import static mars.util.Cpu.Special.PC;
import static mars.util.InstructionSimulator.simulate;
import static mars.util.StateAssertions.assertRegister;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * R format: conditional traps, each instruction with values that trap and values that do not.
 * With an immediate: {@link BasicSignExtendedImmediateExecutionTest}.
 * The columns of the tables follow the operands of the instruction.
 * PC already points to the next instruction during the execution, EPC is the address of the instruction itself.
 * Checked with qemu-mips, except for the registers of coprocessor 0.
 */
class BasicTrapExecutionTest {

    // Cause register: ExcCode (bits 6..2) and two bits that are always 0; all higher bits are 0 here
    private static final int CAUSE_TRAP = 0b01101_00; // Tr, 13
    // the same with BD (bit 31), for an instruction in a delay slot
    private static final int CAUSE_TRAP_IN_A_DELAY_SLOT = 0b1_000000000000000000000000_01101_00; // Tr, 13

    // Status register as after the reset, only EXL is set by the exception: IM, 0, UM, 0, ERL, EXL, IE
    private static final int STATUS_WITH_EXL = 0b11111111_000_1_0_0_1_1;

    private final Cpu cpu = new Cpu();

    @BeforeEach
    void reset() {
        cpu.reset();
        cpu.fillRegisters(0xDEAD_BEEF);
    }

    // equal
    @Test
    void teqTraps() throws Exception {
        cpu.setRegister($t1, 5);
        cpu.setRegister($t2, 5);
        cpu.setRegister(PC, 0x00400008);
        assertThrows(ProcessingException.class, () -> simulate("teq", $t1.number, $t2.number));
        assertRegister(CAUSE_TRAP, cpu, CAUSE);
        assertRegister(0x00400004, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "5 | 6", // smaller
            "6 | 5"  // greater
    })
    void teqDoesNotTrap(int value1, int value2) throws Exception {
        cpu.setRegister($t1, value1);
        cpu.setRegister($t2, value2);
        assertDoesNotThrow(() -> simulate("teq", $t1.number, $t2.number));
    }

    // value1 compared with value2
    // value1 | value2
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "5 | 6", // smaller
            "6 | 5"  // greater
    })
    void tneTraps(int value1, int value2) throws Exception {
        cpu.setRegister($t1, value1);
        cpu.setRegister($t2, value2);
        cpu.setRegister(PC, 0x00400008);
        assertThrows(ProcessingException.class, () -> simulate("tne", $t1.number, $t2.number));
        assertRegister(CAUSE_TRAP, cpu, CAUSE);
        assertRegister(0x00400004, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
    }

    // equal
    @Test
    void tneDoesNotTrap() throws Exception {
        cpu.setRegister($t1, 5);
        cpu.setRegister($t2, 5);
        assertDoesNotThrow(() -> simulate("tne", $t1.number, $t2.number));
    }

    // value1 compared with value2
    // value1 | value2
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0 | 0", // equal
            "6 | 5", // greater
            "0 | -1" // the same the other way round
    })
    void tgeTraps(int value1, int value2) throws Exception {
        cpu.setRegister($t1, value1);
        cpu.setRegister($t2, value2);
        cpu.setRegister(PC, 0x00400008);
        assertThrows(ProcessingException.class, () -> simulate("tge", $t1.number, $t2.number));
        assertRegister(CAUSE_TRAP, cpu, CAUSE);
        assertRegister(0x00400004, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "5  | 6", // smaller
            "-1 | 0", // signs differ: -1 is smaller if signed, greater if unsigned
            "-2 | -1" // both negative
    })
    void tgeDoesNotTrap(int value1, int value2) throws Exception {
        cpu.setRegister($t1, value1);
        cpu.setRegister($t2, value2);
        assertDoesNotThrow(() -> simulate("tge", $t1.number, $t2.number));
    }

    // value1 compared with value2
    // value1 | value2
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0  | 0", // equal
            "6  | 5", // greater
            "-1 | 0"  // signs differ: -1 is smaller if signed, greater if unsigned
    })
    void tgeuTraps(int value1, int value2) throws Exception {
        cpu.setRegister($t1, value1);
        cpu.setRegister($t2, value2);
        cpu.setRegister(PC, 0x00400008);
        assertThrows(ProcessingException.class, () -> simulate("tgeu", $t1.number, $t2.number));
        assertRegister(CAUSE_TRAP, cpu, CAUSE);
        assertRegister(0x00400004, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "5  | 6",  // smaller
            "0  | -1", // the same the other way round
            "-2 | -1"  // both negative
    })
    void tgeuDoesNotTrap(int value1, int value2) throws Exception {
        cpu.setRegister($t1, value1);
        cpu.setRegister($t2, value2);
        assertDoesNotThrow(() -> simulate("tgeu", $t1.number, $t2.number));
    }

    // value1 compared with value2
    // value1 | value2
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "5  | 6", // smaller
            "-1 | 0", // signs differ: -1 is smaller if signed, greater if unsigned
            "-2 | -1" // both negative
    })
    void tltTraps(int value1, int value2) throws Exception {
        cpu.setRegister($t1, value1);
        cpu.setRegister($t2, value2);
        cpu.setRegister(PC, 0x00400008);
        assertThrows(ProcessingException.class, () -> simulate("tlt", $t1.number, $t2.number));
        assertRegister(CAUSE_TRAP, cpu, CAUSE);
        assertRegister(0x00400004, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0 | 0", // equal
            "6 | 5", // greater
            "0 | -1" // the same the other way round
    })
    void tltDoesNotTrap(int value1, int value2) throws Exception {
        cpu.setRegister($t1, value1);
        cpu.setRegister($t2, value2);
        assertDoesNotThrow(() -> simulate("tlt", $t1.number, $t2.number));
    }

    // value1 compared with value2
    // value1 | value2
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "5  | 6",  // smaller
            "0  | -1", // the same the other way round
            "-2 | -1"  // both negative
    })
    void tltuTraps(int value1, int value2) throws Exception {
        cpu.setRegister($t1, value1);
        cpu.setRegister($t2, value2);
        cpu.setRegister(PC, 0x00400008);
        assertThrows(ProcessingException.class, () -> simulate("tltu", $t1.number, $t2.number));
        assertRegister(CAUSE_TRAP, cpu, CAUSE);
        assertRegister(0x00400004, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0  | 0", // equal
            "6  | 5", // greater
            "-1 | 0"  // signs differ: -1 is smaller if signed, greater if unsigned
    })
    void tltuDoesNotTrap(int value1, int value2) throws Exception {
        cpu.setRegister($t1, value1);
        cpu.setRegister($t2, value2);
        assertDoesNotThrow(() -> simulate("tltu", $t1.number, $t2.number));
    }

    // operator | value1 | value2
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "teq  | 5 | 5",
            "tne  | 5 | 6",
            "tge  | 5 | 5",
            "tgeu | 5 | 5",
            "tlt  | 5 | 6",
            "tltu | 5 | 6"
    })
    void trapInADelaySlot(String operator, int value1, int value2) throws Exception {
        cpu.setRegister($t1, value1);
        cpu.setRegister($t2, value2);
        cpu.setRegister(PC, 0x00400008);
        cpu.setInDelaySlot();
        assertThrows(ProcessingException.class, () -> simulate(operator, $t1.number, $t2.number));
        assertRegister(CAUSE_TRAP_IN_A_DELAY_SLOT, cpu, CAUSE);
        assertRegister(0x00400000, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
    }
}