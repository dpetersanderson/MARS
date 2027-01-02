package mars.mips.instructions;

import mars.Globals;
import mars.ProcessingException;
import mars.util.Bits;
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
import static mars.util.Cpu.Fpr.$f1;
import static mars.util.Cpu.Fpr.$f2;
import static mars.util.Cpu.Fpr.$f3;
import static mars.util.Cpu.Gpr.$t1;
import static mars.util.Cpu.Gpr.$t2;
import static mars.util.Cpu.Gpr.$t3;
import static mars.util.Cpu.Gpr.$t4;
import static mars.util.Cpu.Special.PC;
import static mars.util.InstructionSimulator.simulate;
import static mars.util.StateAssertions.assertMemory;
import static mars.util.StateAssertions.assertRegister;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Loads and stores, with their address errors.
 * The tables have the result first, then the address. The offset is -100, the base register is
 * 100 above the address. The limits of the offset are in the tests ...ExtendsTheOffsetWithItsSign.
 * PC already points to the next instruction during the execution, EPC is the address of the instruction itself.
 * Checked with qemu-mips, except for the registers of coprocessor 0.
 */
class BasicLoadStoreExecutionTest {

    // Cause register: ExcCode (bits 6..2) and two bits that are always 0; all higher bits are 0 here
    private static final int CAUSE_LOAD_ADDRESS = 0b00100_00;  // AdEL, 4
    private static final int CAUSE_STORE_ADDRESS = 0b00101_00; // AdES, 5
    // the same with BD (bit 31), for an instruction in a delay slot
    private static final int CAUSE_LOAD_ADDRESS_IN_A_DELAY_SLOT = 0b1_000000000000000000000000_00100_00;  // AdEL, 4
    private static final int CAUSE_STORE_ADDRESS_IN_A_DELAY_SLOT = 0b1_000000000000000000000000_00101_00; // AdES, 5

    // Status register as after the reset, only EXL is set by the exception: IM, 0, UM, 0, ERL, EXL, IE
    private static final int STATUS_WITH_EXL = 0b11111111_000_1_0_0_1_1;

    private final Cpu cpu = new Cpu();

    @BeforeEach
    void reset() {
        cpu.reset();
        cpu.fillRegisters(0xDEAD_BEEF);
        Globals.memory.clear();
    }

    // the word at 0x10010004 has the bytes 01 7f 80 ff (little endian)
    // result | address
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x00000001 | 0x10010004", // smallest positive byte
            "0x0000007f | 0x10010005", // largest positive byte
            "0xffffff80 | 0x10010006", // first byte with the sign bit
            "0xffffffff | 0x10010007"  // all bits set
    })
    void lb(@Bits int result, int address) throws Exception {
        Globals.memory.setWord(0x10010000, 0x11111111);
        Globals.memory.setWord(0x10010004, 0xff807f01);
        Globals.memory.setWord(0x10010008, 0x22222222);
        cpu.setRegister($t2, address + 100);
        simulate("lb", $t1.number, -100, $t2.number);
        assertRegister(result, cpu, $t1);
    }

    // the word at 0x10010004 has the bytes 01 7f 80 ff (little endian)
    // result | address
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x00000001 | 0x10010004", // smallest positive byte
            "0x0000007f | 0x10010005", // largest positive byte
            "0x00000080 | 0x10010006", // first byte with the sign bit
            "0x000000ff | 0x10010007"  // all bits set
    })
    void lbu(@Bits int result, int address) throws Exception {
        Globals.memory.setWord(0x10010000, 0x11111111);
        Globals.memory.setWord(0x10010004, 0xff807f01);
        Globals.memory.setWord(0x10010008, 0x22222222);
        cpu.setRegister($t2, address + 100);
        simulate("lbu", $t1.number, -100, $t2.number);
        assertRegister(result, cpu, $t1);
    }

    // the word at 0x10010004 has the bytes 01 7f 80 ff (little endian)
    // result | address
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x00007f01 | 0x10010004", // lower half, without the sign bit
            "0xffffff80 | 0x10010006"  // upper half, with the sign bit
    })
    void lh(@Bits int result, int address) throws Exception {
        Globals.memory.setWord(0x10010000, 0x11111111);
        Globals.memory.setWord(0x10010004, 0xff807f01);
        Globals.memory.setWord(0x10010008, 0x22222222);
        cpu.setRegister($t2, address + 100);
        simulate("lh", $t1.number, -100, $t2.number);
        assertRegister(result, cpu, $t1);
    }

    // the word at 0x10010004 has the bytes 01 7f 80 ff (little endian)
    // result | address
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x00007f01 | 0x10010004", // lower half, without the sign bit
            "0x0000ff80 | 0x10010006"  // upper half, with the sign bit
    })
    void lhu(@Bits int result, int address) throws Exception {
        Globals.memory.setWord(0x10010000, 0x11111111);
        Globals.memory.setWord(0x10010004, 0xff807f01);
        Globals.memory.setWord(0x10010008, 0x22222222);
        cpu.setRegister($t2, address + 100);
        simulate("lhu", $t1.number, -100, $t2.number);
        assertRegister(result, cpu, $t1);
    }

    // the word at 0x10010004 has the bytes 01 7f 80 ff (little endian)
    @Test
    void lw() throws Exception {
        Globals.memory.setWord(0x10010000, 0x11111111);
        Globals.memory.setWord(0x10010004, 0xff807f01);
        Globals.memory.setWord(0x10010008, 0x22222222);
        cpu.setRegister($t2, 0x10010004 + 100);
        simulate("lw", $t1.number, -100, $t2.number);
        assertRegister(0xff807f01, cpu, $t1);
    }

    // the word at 0x10010004 has the bytes 01 7f 80 ff (little endian)
    @Test
    void ll() throws Exception {
        Globals.memory.setWord(0x10010000, 0x11111111);
        Globals.memory.setWord(0x10010004, 0xff807f01);
        Globals.memory.setWord(0x10010008, 0x22222222);
        cpu.setRegister($t2, 0x10010004 + 100);
        simulate("ll", $t1.number, -100, $t2.number);
        assertRegister(0xff807f01, cpu, $t1);
    }

    // $t1 is 0x55667788 before, each position in the word
    // result | address
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x44667788 | 0x10010004", // only the highest byte is loaded
            "0x33447788 | 0x10010005", // two bytes
            "0x22334488 | 0x10010006", // three bytes
            "0x11223344 | 0x10010007"  // the whole word
    })
    void lwl(int result, int address) throws Exception {
        Globals.memory.setWord(0x10010004, 0x11223344);
        cpu.setRegister($t1, 0x55667788);
        cpu.setRegister($t2, address + 100);
        simulate("lwl", $t1.number, -100, $t2.number);
        assertRegister(result, cpu, $t1);
    }

    // $t1 is 0x55667788 before, each position in the word
    // result | address
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x11223344 | 0x10010004", // the whole word
            "0x55112233 | 0x10010005", // three bytes
            "0x55661122 | 0x10010006", // two bytes
            "0x55667711 | 0x10010007"  // only the lowest byte is loaded
    })
    void lwr(int result, int address) throws Exception {
        Globals.memory.setWord(0x10010004, 0x11223344);
        cpu.setRegister($t1, 0x55667788);
        cpu.setRegister($t2, address + 100);
        simulate("lwr", $t1.number, -100, $t2.number);
        assertRegister(result, cpu, $t1);
    }

    // the word at 0x10010004 is 0x11223344 before; bytes that are not stored keep their value
    // word | address
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x11223378 | 0x10010004", // byte 0
            "0x11227844 | 0x10010005", // byte 1
            "0x11783344 | 0x10010006", // byte 2
            "0x78223344 | 0x10010007"  // byte 3
    })
    void sb(int word, int address) throws Exception {
        Globals.memory.setWord(0x10010004, 0x11223344);
        cpu.setRegister($t1, 0x55667778);
        cpu.setRegister($t2, address + 100);
        simulate("sb", $t1.number, -100, $t2.number);
        assertMemory(word, 0x10010004);
    }

    // the word at 0x10010004 is 0x11223344 before; bytes that are not stored keep their value
    // word | address
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x11227778 | 0x10010004", // lower half
            "0x77783344 | 0x10010006"  // upper half
    })
    void sh(int word, int address) throws Exception {
        Globals.memory.setWord(0x10010004, 0x11223344);
        cpu.setRegister($t1, 0x55667778);
        cpu.setRegister($t2, address + 100);
        simulate("sh", $t1.number, -100, $t2.number);
        assertMemory(word, 0x10010004);
    }

    // the word at 0x10010004 is 0x11223344 before
    @Test
    void sw() throws Exception {
        Globals.memory.setWord(0x10010004, 0x11223344);
        cpu.setRegister($t1, 0x55667778);
        cpu.setRegister($t2, 0x10010004 + 100);
        simulate("sw", $t1.number, -100, $t2.number);
        assertMemory(0x55667778, 0x10010004);
    }

    // the word at 0x10010004 is 0x11223344 before; without ll the result of sc is UNPREDICTABLE
    @Test
    void scAfterLl() throws Exception {
        Globals.memory.setWord(0x10010004, 0x11223344);
        cpu.setRegister($t1, 0x55667778);
        cpu.setRegister($t2, 0x10010004 + 100);
        simulate("ll", $t3.number, -100, $t2.number);
        simulate("sc", $t1.number, -100, $t2.number);
        assertMemory(0x55667778, 0x10010004);
    }

    // MARS has only one processor, so nothing can come between ll and sc
    @Test
    void scAfterLlReportsSuccess() throws Exception {
        cpu.setRegister($t2, 0x10010004 + 100);
        simulate("ll", $t3.number, -100, $t2.number);
        simulate("sc", $t1.number, -100, $t2.number);
        assertRegister(1, cpu, $t1);
    }

    // the word at 0x10010004 is 0x11223344 before; bytes that are not stored keep their value
    // word | address
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x11223355 | 0x10010004", // only the highest byte of the register
            "0x11225566 | 0x10010005", // two bytes
            "0x11556677 | 0x10010006", // three bytes
            "0x55667778 | 0x10010007"  // the whole register
    })
    void swl(int word, int address) throws Exception {
        Globals.memory.setWord(0x10010004, 0x11223344);
        cpu.setRegister($t1, 0x55667778);
        cpu.setRegister($t2, address + 100);
        simulate("swl", $t1.number, -100, $t2.number);
        assertMemory(word, 0x10010004);
    }

    // only one byte is stored, three more would reach the word below
    @Test
    void swlLeavesTheWordBelowUnchanged() throws Exception {
        Globals.memory.setWord(0x10010000, 0x11223344);
        cpu.setRegister($t1, 0x55667778);
        cpu.setRegister($t2, 0x10010004 + 100);
        simulate("swl", $t1.number, -100, $t2.number);
        assertMemory(0x11223344, 0x10010000);
    }

    // the word at 0x10010004 is 0x11223344 before; bytes that are not stored keep their value
    // word | address
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x55667778 | 0x10010004", // the whole register
            "0x66777844 | 0x10010005", // three bytes
            "0x77783344 | 0x10010006", // two bytes
            "0x78223344 | 0x10010007"  // only the lowest byte of the register
    })
    void swr(int word, int address) throws Exception {
        Globals.memory.setWord(0x10010004, 0x11223344);
        cpu.setRegister($t1, 0x55667778);
        cpu.setRegister($t2, address + 100);
        simulate("swr", $t1.number, -100, $t2.number);
        assertMemory(word, 0x10010004);
    }

    // only one byte is stored, three more would reach the word above
    @Test
    void swrLeavesTheWordAboveUnchanged() throws Exception {
        Globals.memory.setWord(0x10010008, 0x11223344);
        cpu.setRegister($t1, 0x55667778);
        cpu.setRegister($t2, 0x10010007 + 100);
        simulate("swr", $t1.number, -100, $t2.number);
        assertMemory(0x11223344, 0x10010008);
    }

    // the bits are not changed: this value is a NaN, a conversion to float and back could replace it by 0x7fc00000
    @Test
    void lwc1() throws Exception {
        Globals.memory.setWord(0x10010000, 0x7f800001);
        cpu.setRegister($t2, 0x10010000 + 100);
        simulate("lwc1", $f1.number, -100, $t2.number);
        assertRegister(0x7f800001, cpu, $f1);
    }

    // the register with the even number gets the low word (little endian)
    @Test
    void ldc1() throws Exception {
        Globals.memory.setWord(0x10010000, 0x11223344);
        Globals.memory.setWord(0x10010004, 0x55667788);
        cpu.setRegister($t2, 0x10010000 + 100);
        simulate("ldc1", $f2.number, -100, $t2.number);
        assertRegister(0x11223344, cpu, $f2);
        assertRegister(0x55667788, cpu, $f3);
    }

    // the bits are not changed: this value is a NaN, a conversion to float and back could replace it by 0x7fc00000
    @Test
    void swc1() throws Exception {
        cpu.setRegister($f1, 0x7f800001);
        cpu.setRegister($t2, 0x10010000 + 100);
        simulate("swc1", $f1.number, -100, $t2.number);
        assertMemory(0x7f800001, 0x10010000);
    }

    // the low word is in the register with the even number (little endian)
    @Test
    void sdc1() throws Exception {
        cpu.setRegister($f2, 0x11223344);
        cpu.setRegister($f3, 0x55667788);
        cpu.setRegister($t2, 0x10010000 + 100);
        simulate("sdc1", $f2.number, -100, $t2.number);
        assertMemory(0x11223344, 0x10010000);
        assertMemory(0x55667788, 0x10010004);
    }

    // Each bit of the address that has to be 0 is set alone: 1 bit for a halfword, 2 for a word, 3 for a doubleword.
    // register 2 is $v0 or $f2, it is not used because of the exception
    // operator | address
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "lh   | 0x10010001",
            "lhu  | 0x10010001",
            "lw   | 0x10010001",
            "lw   | 0x10010002",
            "ll   | 0x10010001",
            "ll   | 0x10010002",
            "lwc1 | 0x10010001",
            "lwc1 | 0x10010002",
            "ldc1 | 0x10010001",
            "ldc1 | 0x10010002",
            "ldc1 | 0x10010004"
    })
    void loadFromAMisalignedAddress(String operator, @Bits int address) throws Exception {
        cpu.setRegister($t2, address + 100);
        cpu.setRegister(PC, 0x00400008);
        assertThrows(ProcessingException.class, () -> simulate(operator, 2, -100, $t2.number));
        assertRegister(CAUSE_LOAD_ADDRESS, cpu, CAUSE);
        assertRegister(0x00400004, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
        assertRegister(address, cpu, BADVADDR);
    }

    // register 2 is $v0 or $f2, it is not used because of the exception
    @ParameterizedTest
    @ValueSource(strings = {"lh", "lhu", "lw", "ll", "lwc1", "ldc1"})
    void loadFromAMisalignedAddressInADelaySlot(String operator) throws Exception {
        cpu.setRegister($t2, 0x10010001 + 100);
        cpu.setRegister(PC, 0x00400008);
        cpu.setInDelaySlot();
        assertThrows(ProcessingException.class, () -> simulate(operator, 2, -100, $t2.number));
        assertRegister(CAUSE_LOAD_ADDRESS_IN_A_DELAY_SLOT, cpu, CAUSE);
        assertRegister(0x00400000, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
    }

    // Each bit of the address that has to be 0 is set alone: 1 bit for a halfword, 2 for a word, 3 for a doubleword.
    // register 2 is $v0 or $f2, it is not used because of the exception
    // operator | address
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "sh   | 0x10010001",
            "sw   | 0x10010001",
            "sw   | 0x10010002",
            "sc   | 0x10010001",
            "sc   | 0x10010002",
            "swc1 | 0x10010001",
            "swc1 | 0x10010002",
            "sdc1 | 0x10010001",
            "sdc1 | 0x10010002",
            "sdc1 | 0x10010004"
    })
    void storeToAMisalignedAddress(String operator, @Bits int address) throws Exception {
        cpu.setRegister($t2, address + 100);
        cpu.setRegister(PC, 0x00400008);
        assertThrows(ProcessingException.class, () -> simulate(operator, 2, -100, $t2.number));
        assertRegister(CAUSE_STORE_ADDRESS, cpu, CAUSE);
        assertRegister(0x00400004, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
        assertRegister(address, cpu, BADVADDR);
    }

    // register 2 is $v0 or $f2, it is not used because of the exception
    @ParameterizedTest
    @ValueSource(strings = {"sh", "sw", "sc", "swc1", "sdc1"})
    void storeToAMisalignedAddressInADelaySlot(String operator) throws Exception {
        cpu.setRegister($t2, 0x10010001 + 100);
        cpu.setRegister(PC, 0x00400008);
        cpu.setInDelaySlot();
        assertThrows(ProcessingException.class, () -> simulate(operator, 2, -100, $t2.number));
        assertRegister(CAUSE_STORE_ADDRESS_IN_A_DELAY_SLOT, cpu, CAUSE);
        assertRegister(0x00400000, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
    }

    // Limits of the offset. The simulation code gets a negative offset in two forms, both must have the same result:
    // extended to 32 bits by the assembler (-32768) or as the 16 bits of the field (0x8000).

    // only the word at 0x10010004 is not 0
    // operator | result | base | offset
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "lb  | 0x00000044 | 0x10008005 | 0x7fff",
            "lb  | 0x00000044 | 0x10018004 | 0x8000",
            "lb  | 0x00000044 | 0x10018004 | -32768",
            "lbu | 0x00000044 | 0x10008005 | 0x7fff",
            "lbu | 0x00000044 | 0x10018004 | 0x8000",
            "lbu | 0x00000044 | 0x10018004 | -32768",
            "lh  | 0x00003344 | 0x10008005 | 0x7fff",
            "lh  | 0x00003344 | 0x10018004 | 0x8000",
            "lh  | 0x00003344 | 0x10018004 | -32768",
            "lhu | 0x00003344 | 0x10008005 | 0x7fff",
            "lhu | 0x00003344 | 0x10018004 | 0x8000",
            "lhu | 0x00003344 | 0x10018004 | -32768",
            "lw  | 0x11223344 | 0x10008005 | 0x7fff",
            "lw  | 0x11223344 | 0x10018004 | 0x8000",
            "lw  | 0x11223344 | 0x10018004 | -32768",
            "ll  | 0x11223344 | 0x10008005 | 0x7fff",
            "ll  | 0x11223344 | 0x10018004 | 0x8000",
            "ll  | 0x11223344 | 0x10018004 | -32768",
            "lwl | 0x44adbeef | 0x10008005 | 0x7fff",
            "lwl | 0x44adbeef | 0x10018004 | 0x8000",
            "lwl | 0x44adbeef | 0x10018004 | -32768",
            "lwr | 0x11223344 | 0x10008005 | 0x7fff",
            "lwr | 0x11223344 | 0x10018004 | 0x8000",
            "lwr | 0x11223344 | 0x10018004 | -32768"
    })
    void loadExtendsTheOffsetWithItsSign(String operator, @Bits int result, int base, int offset) throws Exception {
        Globals.memory.setWord(0x10010004, 0x11223344);
        cpu.setRegister($t2, base);
        simulate(operator, $t1.number, offset, $t2.number);
        assertRegister(result, cpu, $t1);
    }

    // operator | word at 0x10010004 | base | offset
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "sb  | 0x00000044 | 0x10008005 | 0x7fff",
            "sb  | 0x00000044 | 0x10018004 | 0x8000",
            "sb  | 0x00000044 | 0x10018004 | -32768",
            "sh  | 0x00003344 | 0x10008005 | 0x7fff",
            "sh  | 0x00003344 | 0x10018004 | 0x8000",
            "sh  | 0x00003344 | 0x10018004 | -32768",
            "sw  | 0x11223344 | 0x10008005 | 0x7fff",
            "sw  | 0x11223344 | 0x10018004 | 0x8000",
            "sw  | 0x11223344 | 0x10018004 | -32768",
            "swl | 0x00000011 | 0x10008005 | 0x7fff",
            "swl | 0x00000011 | 0x10018004 | 0x8000",
            "swl | 0x00000011 | 0x10018004 | -32768",
            "swr | 0x11223344 | 0x10008005 | 0x7fff",
            "swr | 0x11223344 | 0x10018004 | 0x8000",
            "swr | 0x11223344 | 0x10018004 | -32768"
    })
    void storeExtendsTheOffsetWithItsSign(String operator, @Bits int word, int base, int offset) throws Exception {
        cpu.setRegister($t1, 0x11223344);
        cpu.setRegister($t2, base);
        simulate(operator, $t1.number, offset, $t2.number);
        assertMemory(word, 0x10010004);
    }

    // base | offset
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x10008005 | 0x7fff",
            "0x10018004 | 0x8000",
            "0x10018004 | -32768"
    })
    void scExtendsTheOffsetWithItsSign(int base, int offset) throws Exception {
        cpu.setRegister($t1, 0x11223344);
        cpu.setRegister($t2, base);
        cpu.setRegister($t4, 0x10010004);
        simulate("ll", $t3.number, 0, $t4.number);
        simulate("sc", $t1.number, offset, $t2.number);
        assertMemory(0x11223344, 0x10010004);
    }

    // base | offset
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x10008005 | 0x7fff",
            "0x10018004 | 0x8000",
            "0x10018004 | -32768"
    })
    void lwc1ExtendsTheOffsetWithItsSign(int base, int offset) throws Exception {
        Globals.memory.setWord(0x10010004, 0x11223344);
        cpu.setRegister($t2, base);
        simulate("lwc1", $f1.number, offset, $t2.number);
        assertRegister(0x11223344, cpu, $f1);
    }

    // base | offset
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x10008009 | 0x7fff",
            "0x10018008 | 0x8000",
            "0x10018008 | -32768"
    })
    void ldc1ExtendsTheOffsetWithItsSign(int base, int offset) throws Exception {
        Globals.memory.setWord(0x10010008, 0x11223344);
        Globals.memory.setWord(0x1001000c, 0x55667788);
        cpu.setRegister($t2, base);
        simulate("ldc1", $f2.number, offset, $t2.number);
        assertRegister(0x11223344, cpu, $f2);
        assertRegister(0x55667788, cpu, $f3);
    }

    // base | offset
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x10008005 | 0x7fff",
            "0x10018004 | 0x8000",
            "0x10018004 | -32768"
    })
    void swc1ExtendsTheOffsetWithItsSign(int base, int offset) throws Exception {
        cpu.setRegister($f1, 0x11223344);
        cpu.setRegister($t2, base);
        simulate("swc1", $f1.number, offset, $t2.number);
        assertMemory(0x11223344, 0x10010004);
    }

    // base | offset
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x10008009 | 0x7fff",
            "0x10018008 | 0x8000",
            "0x10018008 | -32768"
    })
    void sdc1ExtendsTheOffsetWithItsSign(int base, int offset) throws Exception {
        cpu.setRegister($f2, 0x11223344);
        cpu.setRegister($f3, 0x55667788);
        cpu.setRegister($t2, base);
        simulate("sdc1", $f2.number, offset, $t2.number);
        assertMemory(0x11223344, 0x10010008);
        assertMemory(0x55667788, 0x1001000c);
    }
}
