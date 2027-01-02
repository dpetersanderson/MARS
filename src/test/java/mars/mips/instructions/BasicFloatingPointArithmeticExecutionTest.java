package mars.mips.instructions;

import mars.util.Bits;
import mars.util.Cpu;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static mars.util.Cpu.Fpr.$f0;
import static mars.util.Cpu.Fpr.$f1;
import static mars.util.Cpu.Fpr.$f2;
import static mars.util.Cpu.Fpr.$f3;
import static mars.util.Cpu.Fpr.$f4;
import static mars.util.Cpu.Fpr.$f6;
import static mars.util.Cpu.Gpr.$t1;
import static mars.util.InstructionSimulator.simulate;
import static mars.util.StateAssertions.assertRegister;
import static mars.util.StateAssertions.assertRegisterPair;

/**
 * Floating point arithmetic and moves without a condition.
 * The columns of the tables follow the operands of the instruction: destination first, then the sources.
 * Checked with qemu-mips.
 * The expected values are for the default modes of the FCSR, which MARS does not have: results are rounded to the
 * nearest value, an invalid operation raises no exception.
 * A NaN has the encoding of MIPS32 Release 1, whose instructions MARS has: the highest bit of the fraction is 0 in a quiet
 * NaN and 1 in a signaling NaN. In Java and in Release 6 (IEEE 754-2008) it is the other way round.
 */
class BasicFloatingPointArithmeticExecutionTest {

    private final Cpu cpu = new Cpu();

    @BeforeEach
    void reset() {
        cpu.reset();
        cpu.fillRegisters(0xDEAD_BEEF);
    }

    // the bits are not changed: this value is a NaN, a conversion to float and back could replace it by 0x7fc00000
    @Test
    void mfc1() throws Exception {
        cpu.setRegister($f1, 0x7f800001);
        simulate("mfc1", $t1.number, $f1.number);
        assertRegister(0x7f800001, cpu, $t1);
    }

    // the bits are not changed: this value is a NaN, a conversion to float and back could replace it by 0x7fc00000
    @Test
    void mtc1() throws Exception {
        cpu.setRegister($t1, 0x7f800001);
        simulate("mtc1", $t1.number, $f1.number);
        assertRegister(0x7f800001, cpu, $f1);
    }

    // result | value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x3fe00000 | 0x3fc00000 | 0x3e800000", // 1.5 + 0.25: exact
            "0x4b800000 | 0x4b800000 | 0x3f800000", // 16777216 + 1: halfway: rounded to the even neighbour
            "0x7f800000 | 0x7f7fffff | 0x7f7fffff"  // largest + largest: largest value twice: infinity
    })
    void add_s(@Bits int result, @Bits int value1, @Bits int value2) throws Exception {
        cpu.setRegister($f1, value1);
        cpu.setRegister($f3, value2);
        simulate("add.s", $f0.number, $f1.number, $f3.number);
        assertRegister(result, cpu, $f0);
    }

    // an invalid operation creates the quiet NaN 0x7fbfffff
    // Infinity + -Infinity
    @Disabled("MARS creates the NaN of Java, 0x7fc00000, which is a signaling NaN in MIPS32 Release 1")
    @Test
    void add_sNewNaNKnownDefect() throws Exception {
        cpu.setRegister($f1, 0x7f800000);
        cpu.setRegister($f3, 0xff800000);
        simulate("add.s", $f0.number, $f1.number, $f3.number);
        assertRegister(0x7fbfffff, cpu, $f0);
    }

    // result | value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x3fa00000 | 0x3fc00000 | 0x3e800000", // 1.5 - 0.25: exact, the order matters
            "0xcb800000 | 0xcb800000 | 0x3f800000", // -16777216 - 1: halfway: rounded to the even neighbour
            "0xff800000 | 0xff7fffff | 0x7f7fffff"  // smallest - largest: smallest value twice: -infinity
    })
    void sub_s(@Bits int result, @Bits int value1, @Bits int value2) throws Exception {
        cpu.setRegister($f1, value1);
        cpu.setRegister($f3, value2);
        simulate("sub.s", $f0.number, $f1.number, $f3.number);
        assertRegister(result, cpu, $f0);
    }

    // an invalid operation creates the quiet NaN 0x7fbfffff
    // Infinity - Infinity
    @Disabled("MARS creates the NaN of Java, 0x7fc00000, which is a signaling NaN in MIPS32 Release 1")
    @Test
    void sub_sNewNaNKnownDefect() throws Exception {
        cpu.setRegister($f1, 0x7f800000);
        cpu.setRegister($f3, 0x7f800000);
        simulate("sub.s", $f0.number, $f1.number, $f3.number);
        assertRegister(0x7fbfffff, cpu, $f0);
    }

    // result | value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0xc0700000 | 0x3fc00000 | 0xc0200000", // 1.5 * -2.5: exact, with a sign
            "0x3e99999a | 0x3dcccccd | 0x40400000", // 0.1 * 3: rounded
            "0x7f800000 | 0x7f7fffff | 0x40000000"  // largest * 2: infinity
    })
    void mul_s(@Bits int result, @Bits int value1, @Bits int value2) throws Exception {
        cpu.setRegister($f1, value1);
        cpu.setRegister($f3, value2);
        simulate("mul.s", $f0.number, $f1.number, $f3.number);
        assertRegister(result, cpu, $f0);
    }

    // an invalid operation creates the quiet NaN 0x7fbfffff
    // Infinity * 0
    @Disabled("MARS creates the NaN of Java, 0x7fc00000, which is a signaling NaN in MIPS32 Release 1")
    @Test
    void mul_sNewNaNKnownDefect() throws Exception {
        cpu.setRegister($f1, 0x7f800000);
        cpu.setRegister($f3, 0x00000000);
        simulate("mul.s", $f0.number, $f1.number, $f3.number);
        assertRegister(0x7fbfffff, cpu, $f0);
    }

    // result | value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x3e800000 | 0x3f800000 | 0x40800000", // 1 / 4: exact, the order matters
            "0x3eaaaaab | 0x3f800000 | 0x40400000", // 1 / 3: rounded
            "0xff800000 | 0x3f800000 | 0x80000000"  // 1 / -0: division by zero keeps the sign
    })
    void div_s(@Bits int result, @Bits int value1, @Bits int value2) throws Exception {
        cpu.setRegister($f1, value1);
        cpu.setRegister($f3, value2);
        simulate("div.s", $f0.number, $f1.number, $f3.number);
        assertRegister(result, cpu, $f0);
    }

    // an invalid operation creates the quiet NaN 0x7fbfffff
    // 0 / 0
    @Disabled("MARS creates the NaN of Java, 0x7fc00000, which is a signaling NaN in MIPS32 Release 1")
    @Test
    void div_sNewNaNKnownDefect() throws Exception {
        cpu.setRegister($f1, 0x00000000);
        cpu.setRegister($f3, 0x00000000);
        simulate("div.s", $f0.number, $f1.number, $f3.number);
        assertRegister(0x7fbfffff, cpu, $f0);
    }

    // result | value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x3ffc0000_00000000 | 0x3ff80000_00000000 | 0x3fd00000_00000000", // 1.5 + 0.25: exact
            "0x43400000_00000000 | 0x43400000_00000000 | 0x3ff00000_00000000", // 9007199254740992 + 1: halfway: rounded to the even neighbour
            "0x3fd33333_33333334 | 0x3fb99999_9999999a | 0x3fc99999_9999999a", // 0.1 + 0.2: the low words count
            "0x7ff00000_00000000 | 0x7fefffff_ffffffff | 0x7fefffff_ffffffff"  // largest + largest: largest value twice: infinity
    })
    void add_d(@Bits long result, @Bits long value1, @Bits long value2) throws Exception {
        cpu.setRegisterPair($f4, value1);
        cpu.setRegisterPair($f6, value2);
        simulate("add.d", $f2.number, $f4.number, $f6.number);
        assertRegisterPair(result, cpu, $f2);
    }

    // an invalid operation creates the quiet NaN 0x7ff7ffffffffffff
    // Infinity + -Infinity
    @Disabled("MARS creates the NaN of Java, 0x7ff8000000000000, which is a signaling NaN in MIPS32 Release 1")
    @Test
    void add_dNewNaNKnownDefect() throws Exception {
        cpu.setRegisterPair($f4, 0x7ff00000_00000000L);
        cpu.setRegisterPair($f6, 0xfff00000_00000000L);
        simulate("add.d", $f2.number, $f4.number, $f6.number);
        assertRegisterPair(0x7ff7ffff_ffffffffL, cpu, $f2);
    }

    // result | value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x3ff40000_00000000 | 0x3ff80000_00000000 | 0x3fd00000_00000000", // 1.5 - 0.25: exact, the order matters
            "0xc3400000_00000000 | 0xc3400000_00000000 | 0x3ff00000_00000000", // -9007199254740992 - 1: halfway: rounded to the even neighbour
            "0x3fc99999_99999999 | 0x3fd33333_33333333 | 0x3fb99999_9999999a", // 0.3 - 0.1: the low words count
            "0xfff00000_00000000 | 0xffefffff_ffffffff | 0x7fefffff_ffffffff"  // smallest - largest: smallest value twice: -infinity
    })
    void sub_d(@Bits long result, @Bits long value1, @Bits long value2) throws Exception {
        cpu.setRegisterPair($f4, value1);
        cpu.setRegisterPair($f6, value2);
        simulate("sub.d", $f2.number, $f4.number, $f6.number);
        assertRegisterPair(result, cpu, $f2);
    }

    // an invalid operation creates the quiet NaN 0x7ff7ffffffffffff
    // Infinity - Infinity
    @Disabled("MARS creates the NaN of Java, 0x7ff8000000000000, which is a signaling NaN in MIPS32 Release 1")
    @Test
    void sub_dNewNaNKnownDefect() throws Exception {
        cpu.setRegisterPair($f4, 0x7ff00000_00000000L);
        cpu.setRegisterPair($f6, 0x7ff00000_00000000L);
        simulate("sub.d", $f2.number, $f4.number, $f6.number);
        assertRegisterPair(0x7ff7ffff_ffffffffL, cpu, $f2);
    }

    // result | value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0xc00e0000_00000000 | 0x3ff80000_00000000 | 0xc0040000_00000000", // 1.5 * -2.5: exact, with a sign
            "0x3fd33333_33333334 | 0x3fb99999_9999999a | 0x40080000_00000000", // 0.1 * 3: rounded
            "0x3f947ae1_47ae147c | 0x3fb99999_9999999a | 0x3fc99999_9999999a", // 0.1 * 0.2: the low words count
            "0x7ff00000_00000000 | 0x7fefffff_ffffffff | 0x40000000_00000000"  // largest * 2: infinity
    })
    void mul_d(@Bits long result, @Bits long value1, @Bits long value2) throws Exception {
        cpu.setRegisterPair($f4, value1);
        cpu.setRegisterPair($f6, value2);
        simulate("mul.d", $f2.number, $f4.number, $f6.number);
        assertRegisterPair(result, cpu, $f2);
    }

    // an invalid operation creates the quiet NaN 0x7ff7ffffffffffff
    // Infinity * 0
    @Disabled("MARS creates the NaN of Java, 0x7ff8000000000000, which is a signaling NaN in MIPS32 Release 1")
    @Test
    void mul_dNewNaNKnownDefect() throws Exception {
        cpu.setRegisterPair($f4, 0x7ff00000_00000000L);
        cpu.setRegisterPair($f6, 0x00000000_00000000L);
        simulate("mul.d", $f2.number, $f4.number, $f6.number);
        assertRegisterPair(0x7ff7ffff_ffffffffL, cpu, $f2);
    }

    // result | value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x3fd00000_00000000 | 0x3ff00000_00000000 | 0x40100000_00000000", // 1 / 4: exact, the order matters
            "0x3fd55555_55555555 | 0x3ff00000_00000000 | 0x40080000_00000000", // 1 / 3: rounded
            "0x3fd55555_55555556 | 0x3fb99999_9999999a | 0x3fd33333_33333333", // 0.1 / 0.3: the low words count
            "0xfff00000_00000000 | 0x3ff00000_00000000 | 0x80000000_00000000"  // 1 / -0: division by zero keeps the sign
    })
    void div_d(@Bits long result, @Bits long value1, @Bits long value2) throws Exception {
        cpu.setRegisterPair($f4, value1);
        cpu.setRegisterPair($f6, value2);
        simulate("div.d", $f2.number, $f4.number, $f6.number);
        assertRegisterPair(result, cpu, $f2);
    }

    // an invalid operation creates the quiet NaN 0x7ff7ffffffffffff
    // 0 / 0
    @Disabled("MARS creates the NaN of Java, 0x7ff8000000000000, which is a signaling NaN in MIPS32 Release 1")
    @Test
    void div_dNewNaNKnownDefect() throws Exception {
        cpu.setRegisterPair($f4, 0x00000000_00000000L);
        cpu.setRegisterPair($f6, 0x00000000_00000000L);
        simulate("div.d", $f2.number, $f4.number, $f6.number);
        assertRegisterPair(0x7ff7ffff_ffffffffL, cpu, $f2);
    }

    // result | value, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x3fc00000 | 0x3fc00000", // 1.5 stays
            "0x3fc00000 | 0xbfc00000", // -1.5 loses its sign
            "0x00000000 | 0x80000000"  // -0 too
    })
    void abs_s(@Bits int result, @Bits int value) throws Exception {
        cpu.setRegister($f1, value);
        simulate("abs.s", $f0.number, $f1.number);
        assertRegister(result, cpu, $f0);
    }

    // result | value, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0xbfc00000 | 0x3fc00000", // 1.5 changes its sign
            "0x3fc00000 | 0xbfc00000", // -1.5 too
            "0x80000000 | 0x00000000"  // 0 too
    })
    void neg_s(@Bits int result, @Bits int value) throws Exception {
        cpu.setRegister($f1, value);
        simulate("neg.s", $f0.number, $f1.number);
        assertRegister(result, cpu, $f0);
    }

    // result | value, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x3fc00000 | 0x40100000", // 2.25: exact
            "0x3fb504f3 | 0x40000000", // 2: rounded
            "0x80000000 | 0x80000000"  // -0: the only negative value with a root
    })
    void sqrt_s(@Bits int result, @Bits int value) throws Exception {
        cpu.setRegister($f1, value);
        simulate("sqrt.s", $f0.number, $f1.number);
        assertRegister(result, cpu, $f0);
    }

    // an invalid operation creates the quiet NaN 0x7fbfffff
    @Disabled("MARS creates the NaN of Java, 0x7fc00000, which is a signaling NaN in MIPS32 Release 1")
    @Test
    void sqrt_sNewNaNKnownDefect() throws Exception {
        cpu.setRegister($f1, 0xbf800000); // -1
        simulate("sqrt.s", $f0.number, $f1.number);
        assertRegister(0x7fbfffff, cpu, $f0);
    }

    // a NaN: no bit is changed
    @Test
    void mov_s() throws Exception {
        cpu.setRegister($f1, 0x7f800001);
        simulate("mov.s", $f0.number, $f1.number);
        assertRegister(0x7f800001, cpu, $f0);
    }

    // result | value, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x3ff80000_00000000 | 0x3ff80000_00000000", // 1.5 stays
            "0x3ff80000_00000000 | 0xbff80000_00000000", // -1.5 loses its sign
            "0x00000000_00000000 | 0x80000000_00000000", // -0 too
            "0x3fb99999_9999999a | 0xbfb99999_9999999a"  // -0.1: the low word stays
    })
    void abs_d(@Bits long result, @Bits long value) throws Exception {
        cpu.setRegisterPair($f4, value);
        simulate("abs.d", $f2.number, $f4.number);
        assertRegisterPair(result, cpu, $f2);
    }

    // result | value, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0xbff80000_00000000 | 0x3ff80000_00000000", // 1.5 changes its sign
            "0x3ff80000_00000000 | 0xbff80000_00000000", // -1.5 too
            "0x80000000_00000000 | 0x00000000_00000000", // 0 too
            "0x3fb99999_9999999a | 0xbfb99999_9999999a"  // -0.1: the low word stays
    })
    void neg_d(@Bits long result, @Bits long value) throws Exception {
        cpu.setRegisterPair($f4, value);
        simulate("neg.d", $f2.number, $f4.number);
        assertRegisterPair(result, cpu, $f2);
    }

    // result | value, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x3ff80000_00000000 | 0x40020000_00000000", // 2.25: exact
            "0x3ff6a09e_667f3bcd | 0x40000000_00000000", // 2: rounded
            "0x3fd43d13_6248490f | 0x3fb99999_9999999a", // 0.1: the low word counts
            "0x80000000_00000000 | 0x80000000_00000000"  // -0: the only negative value with a root
    })
    void sqrt_d(@Bits long result, @Bits long value) throws Exception {
        cpu.setRegisterPair($f4, value);
        simulate("sqrt.d", $f2.number, $f4.number);
        assertRegisterPair(result, cpu, $f2);
    }

    // an invalid operation creates the quiet NaN 0x7ff7ffffffffffff
    @Disabled("MARS creates the NaN of Java, 0x7ff8000000000000, which is a signaling NaN in MIPS32 Release 1")
    @Test
    void sqrt_dNewNaNKnownDefect() throws Exception {
        cpu.setRegisterPair($f4, 0xbff00000_00000000L); // -1
        simulate("sqrt.d", $f2.number, $f4.number);
        assertRegisterPair(0x7ff7ffff_ffffffffL, cpu, $f2);
    }

    // a NaN: no bit is changed
    @Test
    void mov_d() throws Exception {
        cpu.setRegisterPair($f4, 0x7ff80000_00000001L);
        simulate("mov.d", $f2.number, $f4.number);
        assertRegisterPair(0x7ff80000_00000001L, cpu, $f2);
    }
}