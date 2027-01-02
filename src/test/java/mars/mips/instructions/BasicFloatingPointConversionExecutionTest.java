package mars.mips.instructions;

import mars.util.Bits;
import mars.util.Cpu;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static mars.util.Cpu.Fpr.$f0;
import static mars.util.Cpu.Fpr.$f1;
import static mars.util.Cpu.Fpr.$f2;
import static mars.util.InstructionSimulator.simulate;
import static mars.util.StateAssertions.assertRegister;
import static mars.util.StateAssertions.assertRegisterPair;

/**
 * Conversions between single, double and word.
 * The columns of the tables follow the operands of the instruction: destination first, then the sources.
 * Checked with qemu-mips.
 * The expected values are for the default modes of the FCSR, which MARS does not have: cvt rounds to the nearest value,
 * an invalid operation raises no exception.
 */
class BasicFloatingPointConversionExecutionTest {

    private final Cpu cpu = new Cpu();

    @BeforeEach
    void reset() {
        cpu.reset();
        cpu.fillRegisters(0xDEAD_BEEF);
    }

    // the result of an invalid operation is 2147483647
    // result | bits of value
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "3           | 0x40100000", // 2.25: below one half
            "3           | 0x40200000", // 2.5: exactly one half
            "4           | 0x40600000", // 3.5: exactly one half
            "3           | 0x40300000", // 2.75: above one half
            "-2          | 0xc0100000", // -2.25: negative, below one half
            "-2          | 0xc0300000", // -2.75: negative, above one half
            "2147483647  | 0x4f000000", // 2147483648: first value beyond the largest word
            "-2147483648 | 0xcf000000", // smallest word
            "2147483647  | 0xcf000001", // next single below the smallest word
            "2147483647  | 0x7fbfffff"  // NaN
    })
    void ceil_w_s(int result, @Bits int value) throws Exception {
        cpu.setRegister($f1, value);
        simulate("ceil.w.s", $f0.number, $f1.number);
        assertRegister(result, cpu, $f0);
    }

    // the result of an invalid operation is 2147483647
    // result | bits of value
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "2           | 0x40100000", // 2.25: below one half
            "2           | 0x40200000", // 2.5: exactly one half
            "3           | 0x40600000", // 3.5: exactly one half
            "2           | 0x40300000", // 2.75: above one half
            "-3          | 0xc0100000", // -2.25: negative, below one half
            "-3          | 0xc0300000", // -2.75: negative, above one half
            "2147483647  | 0x4f000000", // 2147483648: first value beyond the largest word
            "-2147483648 | 0xcf000000", // smallest word
            "2147483647  | 0xcf000001", // next single below the smallest word
            "2147483647  | 0x7fbfffff"  // NaN
    })
    void floor_w_s(int result, @Bits int value) throws Exception {
        cpu.setRegister($f1, value);
        simulate("floor.w.s", $f0.number, $f1.number);
        assertRegister(result, cpu, $f0);
    }

    // the result of an invalid operation is 2147483647
    // result | bits of value
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0           | 0x3f000000", // 0.5: the even neighbour is 0
            "2           | 0x40100000", // 2.25: below one half
            "2           | 0x40200000", // 2.5: the even neighbour is below
            "4           | 0x40600000", // 3.5: the even neighbour is above
            "3           | 0x40300000", // 2.75: above one half
            "-2          | 0xc0100000", // -2.25: negative, below one half
            "-3          | 0xc0300000", // -2.75: negative, above one half
            "-2          | 0xc0200000", // -2.5: negative, the even neighbour is above
            "-4          | 0xc0600000", // -3.5: negative, the even neighbour is below
            "2147483647  | 0x4f000000", // 2147483648: first value beyond the largest word
            "-2147483648 | 0xcf000000", // smallest word
            "2147483647  | 0xcf000001", // next single below the smallest word
            "2147483647  | 0x7fbfffff"  // NaN
    })
    void round_w_s(int result, @Bits int value) throws Exception {
        cpu.setRegister($f1, value);
        simulate("round.w.s", $f0.number, $f1.number);
        assertRegister(result, cpu, $f0);
    }

    // the result of an invalid operation is 2147483647
    // result | bits of value
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "2           | 0x40100000", // 2.25: below one half
            "2           | 0x40200000", // 2.5: exactly one half
            "3           | 0x40600000", // 3.5: exactly one half
            "2           | 0x40300000", // 2.75: above one half
            "-2          | 0xc0100000", // -2.25: negative, below one half
            "-2          | 0xc0300000", // -2.75: negative, above one half
            "2147483647  | 0x4f000000", // 2147483648: first value beyond the largest word
            "-2147483648 | 0xcf000000", // smallest word
            "2147483647  | 0xcf000001", // next single below the smallest word
            "2147483647  | 0x7fbfffff"  // NaN
    })
    void trunc_w_s(int result, @Bits int value) throws Exception {
        cpu.setRegister($f1, value);
        simulate("trunc.w.s", $f0.number, $f1.number);
        assertRegister(result, cpu, $f0);
    }

    // cvt.w has the rounding mode of the FCSR, the default mode rounds like round.w
    // the result of an invalid operation is 2147483647
    // result | bits of value
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "2           | 0x40100000", // 2.25: below one half
            "2           | 0x40200000", // 2.5: the even neighbour is below
            "4           | 0x40600000", // 3.5: the even neighbour is above
            "3           | 0x40300000", // 2.75: above one half
            "-2          | 0xc0100000", // -2.25: negative, below one half
            "-3          | 0xc0300000", // -2.75: negative, above one half
            "2147483647  | 0x4f000000", // 2147483648: first value beyond the largest word
            "-2147483648 | 0xcf000000", // smallest word
            "2147483647  | 0xcf000001", // next single below the smallest word
            "2147483647  | 0x7fbfffff"  // NaN
    })
    void cvt_w_s(int result, @Bits int value) throws Exception {
        cpu.setRegister($f1, value);
        simulate("cvt.w.s", $f0.number, $f1.number);
        assertRegister(result, cpu, $f0);
    }

    // the result of an invalid operation is 2147483647
    // result | bits of value
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "3           | 0x40020000_00000000", // 2.25: below one half
            "3           | 0x40040000_00000000", // 2.5: exactly one half
            "4           | 0x400c0000_00000000", // 3.5: exactly one half
            "3           | 0x40060000_00000000", // 2.75: above one half
            "-2          | 0xc0020000_00000000", // -2.25: negative, below one half
            "-2          | 0xc0060000_00000000", // -2.75: negative, above one half
            "2147483647  | 0x41dfffff_ffc00000", // largest word
            "2147483647  | 0x41e00000_00000000", // 2147483648: first value beyond the largest word
            "-2147483648 | 0xc1e00000_00000000", // smallest word
            "-2147483648 | 0xc1e00000_001fffff", // just above -2147483649: rounded up to the smallest word
            "2147483647  | 0xc1e00000_00200000", // below the smallest word
            "2147483647  | 0x7ff7ffff_ffffffff"  // NaN
    })
    void ceil_w_d(int result, @Bits long value) throws Exception {
        cpu.setRegisterPair($f2, value);
        simulate("ceil.w.d", $f1.number, $f2.number);
        assertRegister(result, cpu, $f1);
    }

    // the result of an invalid operation is 2147483647
    // result | bits of value
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "2           | 0x40020000_00000000", // 2.25: below one half
            "2           | 0x40040000_00000000", // 2.5: exactly one half
            "3           | 0x400c0000_00000000", // 3.5: exactly one half
            "2           | 0x40060000_00000000", // 2.75: above one half
            "-3          | 0xc0020000_00000000", // -2.25: negative, below one half
            "-3          | 0xc0060000_00000000", // -2.75: negative, above one half
            "2147483647  | 0x41dfffff_ffc00000", // largest word
            "2147483647  | 0x41e00000_00000000", // 2147483648: first value beyond the largest word
            "-2147483648 | 0xc1e00000_00000000", // smallest word
            "2147483647  | 0xc1e00000_00000001", // just below the smallest word: rounded down
            "2147483647  | 0xc1e00000_00200000", // below the smallest word
            "2147483647  | 0x7ff7ffff_ffffffff"  // NaN
    })
    void floor_w_d(int result, @Bits long value) throws Exception {
        cpu.setRegisterPair($f2, value);
        simulate("floor.w.d", $f1.number, $f2.number);
        assertRegister(result, cpu, $f1);
    }

    // the result of an invalid operation is 2147483647
    // result | bits of value
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "2           | 0x40020000_00000000", // 2.25: below one half
            "2           | 0x40040000_00000000", // 2.5: the even neighbour is below
            "4           | 0x400c0000_00000000", // 3.5: the even neighbour is above
            "3           | 0x40060000_00000000", // 2.75: above one half
            "-2          | 0xc0020000_00000000", // -2.25: negative, below one half
            "-3          | 0xc0060000_00000000", // -2.75: negative, above one half
            "2147483647  | 0x41dfffff_ffc00000", // largest word
            "2147483647  | 0x41e00000_00000000", // 2147483648: first value beyond the largest word
            "-2147483648 | 0xc1e00000_00000000", // smallest word
            "-2147483648 | 0xc1e00000_00100000", // -2147483648.5: the even neighbour is the smallest word
            "2147483647  | 0xc1e00000_00100001", // just below -2147483648.5: rounded down
            "2147483647  | 0xc1e00000_00200000", // below the smallest word
            "2147483647  | 0x7ff7ffff_ffffffff"  // NaN
    })
    void round_w_d(int result, @Bits long value) throws Exception {
        cpu.setRegisterPair($f2, value);
        simulate("round.w.d", $f1.number, $f2.number);
        assertRegister(result, cpu, $f1);
    }

    // the result of an invalid operation is 2147483647
    // result | bits of value
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0           | 0x3fe00000_00000000", // 0.5: between 0 and 1
            "2           | 0x40020000_00000000", // 2.25: below one half
            "2           | 0x40040000_00000000", // 2.5: exactly one half
            "3           | 0x400c0000_00000000", // 3.5: exactly one half
            "2           | 0x40060000_00000000", // 2.75: above one half
            "-2          | 0xc0020000_00000000", // -2.25: negative, below one half
            "-2          | 0xc0060000_00000000", // -2.75: negative, above one half
            "2147483647  | 0x41dfffff_ffc00000", // largest word
            "2147483647  | 0x41e00000_00000000", // 2147483648: first value beyond the largest word
            "-2147483648 | 0xc1e00000_00000000", // smallest word
            "-2147483648 | 0xc1e00000_001fffff", // just above -2147483649: rounded towards 0 to the smallest word
            "2147483647  | 0xc1e00000_00200000", // below the smallest word
            "2147483647  | 0x7ff7ffff_ffffffff"  // NaN
    })
    void trunc_w_d(int result, @Bits long value) throws Exception {
        cpu.setRegisterPair($f2, value);
        simulate("trunc.w.d", $f1.number, $f2.number);
        assertRegister(result, cpu, $f1);
    }

    // cvt.w has the rounding mode of the FCSR, the default mode rounds like round.w
    // the result of an invalid operation is 2147483647
    // result | bits of value
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "2           | 0x40020000_00000000", // 2.25: below one half
            "2           | 0x40040000_00000000", // 2.5: the even neighbour is below
            "4           | 0x400c0000_00000000", // 3.5: the even neighbour is above
            "3           | 0x40060000_00000000", // 2.75: above one half
            "-2          | 0xc0020000_00000000", // -2.25: negative, below one half
            "-3          | 0xc0060000_00000000", // -2.75: negative, above one half
            "2147483647  | 0x41dfffff_ffc00000", // largest word
            "2147483647  | 0x41e00000_00000000", // 2147483648: first value beyond the largest word
            "-2147483648 | 0xc1e00000_00000000", // smallest word
            "-2147483648 | 0xc1e00000_00100000", // -2147483648.5: the even neighbour is the smallest word
            "2147483647  | 0xc1e00000_00100001", // just below -2147483648.5: rounded down
            "2147483647  | 0xc1e00000_00200000", // below the smallest word
            "2147483647  | 0x7ff7ffff_ffffffff"  // NaN
    })
    void cvt_w_d(int result, @Bits long value) throws Exception {
        cpu.setRegisterPair($f2, value);
        simulate("cvt.w.d", $f1.number, $f2.number);
        assertRegister(result, cpu, $f1);
    }

    // bits of result | value
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0xc0a00000 | -5",      // exact, with a sign
            "0x4b800000 | 16777217" // first word a single cannot represent
    })
    void cvt_s_w(@Bits int result, int value) throws Exception {
        cpu.setRegister($f1, value);
        simulate("cvt.s.w", $f0.number, $f1.number);
        assertRegister(result, cpu, $f0);
    }

    // bits of result | value
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x41dfffff_ffc00000 | 2147483647", // largest word
            "0xc1e00000_00000000 | -2147483648" // smallest word
    })
    void cvt_d_w(@Bits long result, int value) throws Exception {
        cpu.setRegister($f1, value);
        simulate("cvt.d.w", $f2.number, $f1.number);
        assertRegisterPair(result, cpu, $f2);
    }

    // bits of result | bits of value
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0xbff80000_00000000 | 0xbfc00000", // -1.5: exact, with a sign
            "0x3fb99999_a0000000 | 0x3dcccccd", // 0.1: keeps the error of the single
            "0x7ff00000_00000000 | 0x7f800000"  // infinity stays
    })
    void cvt_d_s(@Bits long result, @Bits int value) throws Exception {
        cpu.setRegister($f1, value);
        simulate("cvt.d.s", $f2.number, $f1.number);
        assertRegisterPair(result, cpu, $f2);
    }

    // bits of result | bits of value
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0xbfc00000 | 0xbff80000_00000000", // -1.5: exact, with a sign
            "0x3dcccccd | 0x3fb99999_9999999a", // 0.1: rounded
            "0x7f800000 | 0x7e37e43c_8800759c"  // 1E300: too large, infinity
    })
    void cvt_s_d(@Bits int result, @Bits long value) throws Exception {
        cpu.setRegisterPair($f2, value);
        simulate("cvt.s.d", $f1.number, $f2.number);
        assertRegister(result, cpu, $f1);
    }
}