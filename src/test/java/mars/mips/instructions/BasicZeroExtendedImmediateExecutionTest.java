package mars.mips.instructions;

import mars.util.Bits;
import mars.util.Cpu;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static mars.util.Cpu.Gpr.$t1;
import static mars.util.Cpu.Gpr.$t2;
import static mars.util.InstructionSimulator.simulate;
import static mars.util.StateAssertions.assertRegister;

/**
 * I format, the immediate is extended with zeros: bitwise logic.
 * lui is here too, although it extends nothing: the immediate becomes the upper half of the register.
 * The columns of the tables follow the operands of the instruction: destination first, then the sources.
 * Checked with qemu-mips.
 */
class BasicZeroExtendedImmediateExecutionTest {

    private final Cpu cpu = new Cpu();

    @BeforeEach
    void reset() {
        cpu.reset();
        cpu.fillRegisters(0xDEAD_BEEF);
    }

    // result | value | immediate
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x00000303 | 0x0f0f0f0f | 0x3333", // each combination of two bits, the upper half becomes 0
            "0x00007fff | 0xffffffff | 0x7fff", // largest immediate without the upper bit
            "0x00008000 | 0xffffffff | 0x8000", // only the upper bit: it is not a sign
            "0x0000ffff | 0xffffffff | 0xffff", // extended with zeros: the upper half becomes 0
            "0x00000000 | 0xffffffff | 0x0000"  // smallest immediate
    })
    void andi(@Bits int result, @Bits int value, int immediate) throws Exception {
        cpu.setRegister($t2, value);
        simulate("andi", $t1.number, $t2.number, immediate);
        assertRegister(result, cpu, $t1);
    }

    // result | value | immediate
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x0f0f3f3f | 0x0f0f0f0f | 0x3333", // each combination of two bits, the upper half stays
            "0x00007fff | 0x00000000 | 0x7fff", // largest immediate without the upper bit
            "0x00008000 | 0x00000000 | 0x8000", // only the upper bit: it is not a sign
            "0x0000ffff | 0x00000000 | 0xffff", // extended with zeros: the upper half stays 0
            "0x0f0f0f0f | 0x0f0f0f0f | 0x0000"  // smallest immediate
    })
    void ori(int result, int value, int immediate) throws Exception {
        cpu.setRegister($t2, value);
        simulate("ori", $t1.number, $t2.number, immediate);
        assertRegister(result, cpu, $t1);
    }

    // result | value | immediate
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x0f0f3c3c | 0x0f0f0f0f | 0x3333", // each combination of two bits, the upper half stays
            "0x00007fff | 0x00000000 | 0x7fff", // largest immediate without the upper bit
            "0x00008000 | 0x00000000 | 0x8000", // only the upper bit: it is not a sign
            "0x0000ffff | 0x00000000 | 0xffff", // extended with zeros: the upper half stays 0
            "0x0f0f0f0f | 0x0f0f0f0f | 0x0000"  // smallest immediate
    })
    void xori(int result, int value, int immediate) throws Exception {
        cpu.setRegister($t2, value);
        simulate("xori", $t1.number, $t2.number, immediate);
        assertRegister(result, cpu, $t1);
    }

    // result | immediate
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x7fff0000 | 0x7fff", // largest positive result
            "0x80000000 | 0x8000", // the immediate has the sign bit
            "0xffff0000 | 0xffff", // largest immediate
            "0x00010000 | 1",      // the lowest bit goes to bit 16
            "0x00000000 | 0"       // smallest immediate
    })
    void lui(@Bits int result, int immediate) throws Exception {
        simulate("lui", $t1.number, immediate);
        assertRegister(result, cpu, $t1);
    }
}
