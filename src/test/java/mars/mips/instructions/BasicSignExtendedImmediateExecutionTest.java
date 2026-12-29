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
 * I format, the immediate is extended with its sign: arithmetic, comparisons and conditional traps.
 * The address of loads and stores is in {@link BasicLoadStoreExecutionTest}.
 * The columns of the tables follow the operands of the instruction: destination first, then the sources.
 * The simulation code gets a negative immediate in two forms, both must have the same result: extended to 32 bits by
 * the assembler (-32768) or as the 16 bits of the field (0x8000).
 * PC already points to the next instruction during the execution, EPC is the address of the instruction itself.
 * Checked with qemu-mips, except for the registers of coprocessor 0.
 */
class BasicSignExtendedImmediateExecutionTest {

    // Cause register: ExcCode (bits 6..2) and two bits that are always 0; all higher bits are 0 here
    private static final int CAUSE_OVERFLOW = 0b01100_00; // Ov, 12
    private static final int CAUSE_TRAP = 0b01101_00; // Tr, 13
    // the same with BD (bit 31), for an instruction in a delay slot
    private static final int CAUSE_OVERFLOW_IN_A_DELAY_SLOT = 0b1_000000000000000000000000_01100_00; // Ov, 12
    private static final int CAUSE_TRAP_IN_A_DELAY_SLOT = 0b1_000000000000000000000000_01101_00; // Tr, 13

    // Status register as after the reset, only EXL is set by the exception: IM, 0, UM, 0, ERL, EXL, IE
    private static final int STATUS_WITH_EXL = 0b11111111_000_1_0_0_1_1;

    private final Cpu cpu = new Cpu();

    @BeforeEach
    void reset() {
        cpu.reset();
        cpu.fillRegisters(0xDEAD_BEEF);
    }

    // result | value | immediate
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "-50         | 50          | -100",   // an ordinary case
            "32767       | 0           | 0x7fff", // largest immediate
            "-32768      | 0           | 0x8000", // smallest immediate
            "-32768      | 0           | -32768", // the same, extended by the assembler
            "2147483647  | 2147483646  | 1",      // largest result
            "-2147483648 | -2147483647 | -1",     // smallest result
            "-1          | 0           | -1",     // different signs never overflow: positive + negative, negative sum
            "2147483646  | 2147483647  | -1",     // positive + negative, positive sum
            "-2147483647 | -2147483648 | 1",      // negative + positive, negative sum
            "0           | 0           | 0",      // smallest sum that is not negative
            "0           | -1          | 1"       // negative + positive, positive sum
    })
    void addi(int result, int value, int immediate) throws Exception {
        cpu.setRegister($t2, value);
        simulate("addi", $t1.number, $t2.number, immediate);
        assertRegister(result, cpu, $t1);
    }

    // value | immediate
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "2147483647  | 1", // first result beyond the largest
            "-2147483648 | -1" // first result below the smallest
    })
    void addiOverflow(int value, int immediate) throws Exception {
        cpu.setRegister($t1, 0xDEAD_BEEF);
        cpu.setRegister($t2, value);
        cpu.setRegister(PC, 0x00400008);
        assertThrows(ProcessingException.class, () -> simulate("addi", $t1.number, $t2.number, immediate));
        assertRegister(CAUSE_OVERFLOW, cpu, CAUSE);
        assertRegister(0x00400004, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
        assertRegister(0xDEAD_BEEF, cpu, $t1);
    }

    @Test
    void addiOverflowInADelaySlot() throws Exception {
        cpu.setRegister($t2, 2147483647);
        cpu.setRegister(PC, 0x00400008);
        cpu.setInDelaySlot();
        assertThrows(ProcessingException.class, () -> simulate("addi", $t1.number, $t2.number, 1));
        assertRegister(CAUSE_OVERFLOW_IN_A_DELAY_SLOT, cpu, CAUSE);
        assertRegister(0x00400000, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
    }

    // result | value | immediate
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "-50         | 50          | -100",   // an ordinary case
            "32767       | 0           | 0x7fff", // largest immediate
            "-32768      | 0           | 0x8000", // smallest immediate
            "-32768      | 0           | -32768", // the same, extended by the assembler
            "-2147483648 | 2147483647  | 1",      // no overflow where addi has one
            "2147483647  | -2147483648 | -1"      // the same at the other end
    })
    void addiu(int result, int value, int immediate) throws Exception {
        cpu.setRegister($t2, value);
        simulate("addiu", $t1.number, $t2.number, immediate);
        assertRegister(result, cpu, $t1);
    }

    // result | value | immediate
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "1 | 5      | 6",      // smaller
            "0 | 0      | 0",      // equal
            "0 | 6      | 5",      // greater
            "1 | -1     | 0",      // signs differ: -1 is smaller if signed, greater if unsigned
            "0 | 0      | -1",     // the same the other way round
            "1 | -2     | -1",     // both negative
            "1 | 32766  | 0x7fff", // largest immediate: smaller
            "0 | 32767  | 0x7fff", // largest immediate: equal
            "1 | -32769 | 0x8000", // smallest immediate: smaller
            "1 | -32769 | -32768", // the same, extended by the assembler
            "0 | -32768 | 0x8000", // smallest immediate: equal
            "0 | -32768 | -32768"  // the same, extended by the assembler
    })
    void slti(int result, int value, int immediate) throws Exception {
        cpu.setRegister($t2, value);
        simulate("slti", $t1.number, $t2.number, immediate);
        assertRegister(result, cpu, $t1);
    }

    // result | value | immediate
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "1 | 5      | 6",      // smaller
            "0 | 0      | 0",      // equal
            "0 | 6      | 5",      // greater
            "0 | -1     | 0",      // signs differ: -1 is smaller if signed, greater if unsigned
            "1 | 0      | -1",     // the same the other way round
            "1 | -2     | -1",     // both negative
            "1 | 65536  | 0xffff", // extended with its sign, -1 is the largest value; with zeros it would be 65535
            "1 | 65536  | -1",     // the same, extended by the assembler
            "1 | 32766  | 0x7fff", // largest immediate: smaller
            "0 | 32767  | 0x7fff", // largest immediate: equal
            "1 | -32769 | 0x8000", // smallest immediate: smaller
            "1 | -32769 | -32768", // the same, extended by the assembler
            "0 | -32768 | 0x8000", // smallest immediate: equal
            "0 | -32768 | -32768"  // the same, extended by the assembler
    })
    void sltiu(int result, int value, int immediate) throws Exception {
        cpu.setRegister($t2, value);
        simulate("sltiu", $t1.number, $t2.number, immediate);
        assertRegister(result, cpu, $t1);
    }

    // value compared with the immediate
    // value | immediate
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "5      | 5",      // equal
            "-1     | 0xffff", // extended with its sign, -1 is equal to -1
            "-1     | -1",     // the same, extended by the assembler
            "32767  | 0x7fff", // largest immediate: equal
            "-32768 | 0x8000", // smallest immediate: equal
            "-32768 | -32768"  // the same, extended by the assembler
    })
    void teqiTraps(int value, int immediate) throws Exception {
        cpu.setRegister($t1, value);
        cpu.setRegister(PC, 0x00400008);
        assertThrows(ProcessingException.class, () -> simulate("teqi", $t1.number, immediate));
        assertRegister(CAUSE_TRAP, cpu, CAUSE);
        assertRegister(0x00400004, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "5 | 6", // smaller
            "6 | 5"  // greater
    })
    void teqiDoesNotTrap(int value, int immediate) throws Exception {
        cpu.setRegister($t1, value);
        assertDoesNotThrow(() -> simulate("teqi", $t1.number, immediate));
    }

    // value compared with the immediate
    // value | immediate
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "5 | 6", // smaller
            "6 | 5"  // greater
    })
    void tneiTraps(int value, int immediate) throws Exception {
        cpu.setRegister($t1, value);
        cpu.setRegister(PC, 0x00400008);
        assertThrows(ProcessingException.class, () -> simulate("tnei", $t1.number, immediate));
        assertRegister(CAUSE_TRAP, cpu, CAUSE);
        assertRegister(0x00400004, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "5      | 5",      // equal
            "-1     | 0xffff", // extended with its sign, -1 is equal to -1
            "-1     | -1",     // the same, extended by the assembler
            "32767  | 0x7fff", // largest immediate: equal
            "-32768 | 0x8000", // smallest immediate: equal
            "-32768 | -32768"  // the same, extended by the assembler
    })
    void tneiDoesNotTrap(int value, int immediate) throws Exception {
        cpu.setRegister($t1, value);
        assertDoesNotThrow(() -> simulate("tnei", $t1.number, immediate));
    }

    // value compared with the immediate
    // value | immediate
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0      | 0",      // equal
            "6      | 5",      // greater
            "0      | -1",     // the same the other way round
            "32767  | 0x7fff", // largest immediate: equal
            "-32768 | 0x8000", // smallest immediate: equal
            "-32768 | -32768"  // the same, extended by the assembler
    })
    void tgeiTraps(int value, int immediate) throws Exception {
        cpu.setRegister($t1, value);
        cpu.setRegister(PC, 0x00400008);
        assertThrows(ProcessingException.class, () -> simulate("tgei", $t1.number, immediate));
        assertRegister(CAUSE_TRAP, cpu, CAUSE);
        assertRegister(0x00400004, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "5      | 6",      // smaller
            "-1     | 0",      // signs differ: -1 is smaller if signed, greater if unsigned
            "-2     | -1",     // both negative
            "32766  | 0x7fff", // largest immediate: smaller
            "-32769 | 0x8000", // smallest immediate: smaller
            "-32769 | -32768"  // the same, extended by the assembler
    })
    void tgeiDoesNotTrap(int value, int immediate) throws Exception {
        cpu.setRegister($t1, value);
        assertDoesNotThrow(() -> simulate("tgei", $t1.number, immediate));
    }

    // value compared with the immediate
    // value | immediate
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0      | 0",      // equal
            "6      | 5",      // greater
            "-1     | 0",      // signs differ: -1 is smaller if signed, greater if unsigned
            "32767  | 0x7fff", // largest immediate: equal
            "-32768 | 0x8000", // smallest immediate: equal
            "-32768 | -32768"  // the same, extended by the assembler
    })
    void tgeiuTraps(int value, int immediate) throws Exception {
        cpu.setRegister($t1, value);
        cpu.setRegister(PC, 0x00400008);
        assertThrows(ProcessingException.class, () -> simulate("tgeiu", $t1.number, immediate));
        assertRegister(CAUSE_TRAP, cpu, CAUSE);
        assertRegister(0x00400004, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "5      | 6",      // smaller
            "0      | -1",     // the same the other way round
            "-2     | -1",     // both negative
            "65536  | 0xffff", // extended with its sign, -1 is the largest value; with zeros it would be 65535
            "65536  | -1",     // the same, extended by the assembler
            "32766  | 0x7fff", // largest immediate: smaller
            "-32769 | 0x8000", // smallest immediate: smaller
            "-32769 | -32768"  // the same, extended by the assembler
    })
    void tgeiuDoesNotTrap(int value, int immediate) throws Exception {
        cpu.setRegister($t1, value);
        assertDoesNotThrow(() -> simulate("tgeiu", $t1.number, immediate));
    }

    // value compared with the immediate
    // value | immediate
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "5      | 6",      // smaller
            "-1     | 0",      // signs differ: -1 is smaller if signed, greater if unsigned
            "-2     | -1",     // both negative
            "32766  | 0x7fff", // largest immediate: smaller
            "-32769 | 0x8000", // smallest immediate: smaller
            "-32769 | -32768"  // the same, extended by the assembler
    })
    void tltiTraps(int value, int immediate) throws Exception {
        cpu.setRegister($t1, value);
        cpu.setRegister(PC, 0x00400008);
        assertThrows(ProcessingException.class, () -> simulate("tlti", $t1.number, immediate));
        assertRegister(CAUSE_TRAP, cpu, CAUSE);
        assertRegister(0x00400004, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0      | 0",      // equal
            "6      | 5",      // greater
            "0      | -1",     // the same the other way round
            "32767  | 0x7fff", // largest immediate: equal
            "-32768 | 0x8000", // smallest immediate: equal
            "-32768 | -32768"  // the same, extended by the assembler
    })
    void tltiDoesNotTrap(int value, int immediate) throws Exception {
        cpu.setRegister($t1, value);
        assertDoesNotThrow(() -> simulate("tlti", $t1.number, immediate));
    }

    // value compared with the immediate
    // value | immediate
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "5      | 6",      // smaller
            "0      | -1",     // the same the other way round
            "-2     | -1",     // both negative
            "65536  | 0xffff", // extended with its sign, -1 is the largest value; with zeros it would be 65535
            "65536  | -1",     // the same, extended by the assembler
            "32766  | 0x7fff", // largest immediate: smaller
            "-32769 | 0x8000", // smallest immediate: smaller
            "-32769 | -32768"  // the same, extended by the assembler
    })
    void tltiuTraps(int value, int immediate) throws Exception {
        cpu.setRegister($t1, value);
        cpu.setRegister(PC, 0x00400008);
        assertThrows(ProcessingException.class, () -> simulate("tltiu", $t1.number, immediate));
        assertRegister(CAUSE_TRAP, cpu, CAUSE);
        assertRegister(0x00400004, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0      | 0",      // equal
            "6      | 5",      // greater
            "-1     | 0",      // signs differ: -1 is smaller if signed, greater if unsigned
            "32767  | 0x7fff", // largest immediate: equal
            "-32768 | 0x8000", // smallest immediate: equal
            "-32768 | -32768"  // the same, extended by the assembler
    })
    void tltiuDoesNotTrap(int value, int immediate) throws Exception {
        cpu.setRegister($t1, value);
        assertDoesNotThrow(() -> simulate("tltiu", $t1.number, immediate));
    }

    // operator | value | immediate
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "teqi  | 5 | 5",
            "tnei  | 5 | 6",
            "tgei  | 5 | 5",
            "tgeiu | 5 | 5",
            "tlti  | 5 | 6",
            "tltiu | 5 | 6"
    })
    void trapImmediateInADelaySlot(String operator, int value, int immediate) throws Exception {
        cpu.setRegister($t1, value);
        cpu.setRegister(PC, 0x00400008);
        cpu.setInDelaySlot();
        assertThrows(ProcessingException.class, () -> simulate(operator, $t1.number, immediate));
        assertRegister(CAUSE_TRAP_IN_A_DELAY_SLOT, cpu, CAUSE);
        assertRegister(0x00400000, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
    }
}
