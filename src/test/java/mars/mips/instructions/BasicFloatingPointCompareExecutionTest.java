package mars.mips.instructions;

import mars.util.Bits;
import mars.util.Cpu;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static mars.util.Cpu.Fcr.FCCR;
import static mars.util.Cpu.Fpr.$f0;
import static mars.util.Cpu.Fpr.$f1;
import static mars.util.Cpu.Fpr.$f2;
import static mars.util.Cpu.Fpr.$f4;
import static mars.util.InstructionSimulator.simulate;
import static mars.util.StateAssertions.assertRegister;

/**
 * Floating point comparisons: they set or clear a condition code in the FCCR.
 * The columns of the tables follow the operands of the instruction.
 * Checked with qemu-mips.
 * The expected values are for the default modes of the FCSR, of which MARS has only the condition codes: a NaN raises
 * no exception.
 */
class BasicFloatingPointCompareExecutionTest {

    private final Cpu cpu = new Cpu();

    @BeforeEach
    void reset() {
        cpu.reset();
        cpu.fillRegisters(0xDEAD_BEEF);
    }

    // value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x3f800000 | 0x3f800000", // 1 and 1: equal
            "0x00000000 | 0x80000000"  // 0 and -0 are equal
    })
    void c_eq_sTrue(@Bits int value1, @Bits int value2) throws Exception {
        cpu.setRegister($f0, value1);
        cpu.setRegister($f1, value2);
        simulate("c.eq.s", $f0.number, $f1.number);
        assertRegister(0b1, cpu, FCCR);
    }

    // FCC0 is set before, so it has to be cleared
    // value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x3f800000 | 0x40000000", // 1 and 2: smaller
            "0x40000000 | 0x3f800000", // 2 and 1: greater
            "0x7fbfffff | 0x3f800000", // NaN is not comparable
            "0x3f800000 | 0x7fbfffff"  // on both sides
    })
    void c_eq_sFalse(@Bits int value1, @Bits int value2) throws Exception {
        cpu.setRegister($f0, value1);
        cpu.setRegister($f1, value2);
        cpu.setRegister(FCCR, 0b1);
        simulate("c.eq.s", $f0.number, $f1.number);
        assertRegister(0b0, cpu, FCCR);
    }

    // 1 and 1: equal
    // cc | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0 | 0b00000001", // smallest cc
            "1 | 0b00000010",
            "7 | 0b10000000"  // largest cc
    })
    void c_eq_sSetsOnlyTheNamedConditionCode(int cc, @Bits int fccr) throws Exception {
        cpu.setRegister($f0, 0x3f800000);
        cpu.setRegister($f1, 0x3f800000);
        cpu.setRegister(FCCR, 0b00000000);
        simulate("c.eq.s", cc, $f0.number, $f1.number);
        assertRegister(fccr, cpu, FCCR);
    }

    // 1 and 2: smaller
    // cc | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0 | 0b11111110", // smallest cc
            "1 | 0b11111101",
            "7 | 0b01111111"  // largest cc
    })
    void c_eq_sClearsOnlyTheNamedConditionCode(int cc, @Bits int fccr) throws Exception {
        cpu.setRegister($f0, 0x3f800000);
        cpu.setRegister($f1, 0x40000000);
        cpu.setRegister(FCCR, 0b11111111);
        simulate("c.eq.s", cc, $f0.number, $f1.number);
        assertRegister(fccr, cpu, FCCR);
    }

    // FCC1 is set before, so it has to be cleared
    // value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x3f800000 | 0x40000000", // 1 and 2: smaller
            "0x40000000 | 0x3f800000", // 2 and 1: greater
            "0x7fbfffff | 0x3f800000", // NaN is not comparable
            "0x3f800000 | 0x7fbfffff"  // on both sides
    })
    void c_eq_sNamedConditionCodeFalse(@Bits int value1, @Bits int value2) throws Exception {
        cpu.setRegister($f0, value1);
        cpu.setRegister($f1, value2);
        cpu.setRegister(FCCR, 0b11);
        simulate("c.eq.s", 1, $f0.number, $f1.number);
        assertRegister(0b01, cpu, FCCR);
    }

    // 1 and 2: smaller
    @Test
    void c_lt_sTrue() throws Exception {
        cpu.setRegister($f0, 0x3f800000);
        cpu.setRegister($f1, 0x40000000);
        simulate("c.lt.s", $f0.number, $f1.number);
        assertRegister(0b1, cpu, FCCR);
    }

    // FCC0 is set before, so it has to be cleared
    // value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x3f800000 | 0x3f800000", // 1 and 1: equal
            "0x40000000 | 0x3f800000", // 2 and 1: greater
            "0x00000000 | 0x80000000", // 0 and -0 are equal
            "0x7fbfffff | 0x3f800000", // NaN is not comparable
            "0x3f800000 | 0x7fbfffff"  // on both sides
    })
    void c_lt_sFalse(@Bits int value1, @Bits int value2) throws Exception {
        cpu.setRegister($f0, value1);
        cpu.setRegister($f1, value2);
        cpu.setRegister(FCCR, 0b1);
        simulate("c.lt.s", $f0.number, $f1.number);
        assertRegister(0b0, cpu, FCCR);
    }

    // 1 and 2: smaller
    // cc | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0 | 0b00000001", // smallest cc
            "1 | 0b00000010",
            "7 | 0b10000000"  // largest cc
    })
    void c_lt_sSetsOnlyTheNamedConditionCode(int cc, @Bits int fccr) throws Exception {
        cpu.setRegister($f0, 0x3f800000);
        cpu.setRegister($f1, 0x40000000);
        cpu.setRegister(FCCR, 0b00000000);
        simulate("c.lt.s", cc, $f0.number, $f1.number);
        assertRegister(fccr, cpu, FCCR);
    }

    // 1 and 1: equal
    // cc | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0 | 0b11111110", // smallest cc
            "1 | 0b11111101",
            "7 | 0b01111111"  // largest cc
    })
    void c_lt_sClearsOnlyTheNamedConditionCode(int cc, @Bits int fccr) throws Exception {
        cpu.setRegister($f0, 0x3f800000);
        cpu.setRegister($f1, 0x3f800000);
        cpu.setRegister(FCCR, 0b11111111);
        simulate("c.lt.s", cc, $f0.number, $f1.number);
        assertRegister(fccr, cpu, FCCR);
    }

    // FCC1 is set before, so it has to be cleared
    // value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x40000000 | 0x3f800000", // 2 and 1: greater
            "0x7fbfffff | 0x3f800000", // NaN is not comparable
            "0x3f800000 | 0x7fbfffff"  // on both sides
    })
    void c_lt_sNamedConditionCodeFalse(@Bits int value1, @Bits int value2) throws Exception {
        cpu.setRegister($f0, value1);
        cpu.setRegister($f1, value2);
        cpu.setRegister(FCCR, 0b11);
        simulate("c.lt.s", 1, $f0.number, $f1.number);
        assertRegister(0b01, cpu, FCCR);
    }

    // value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x3f800000 | 0x40000000", // 1 and 2: smaller
            "0x3f800000 | 0x3f800000", // 1 and 1: equal
            "0x00000000 | 0x80000000"  // 0 and -0 are equal
    })
    void c_le_sTrue(@Bits int value1, @Bits int value2) throws Exception {
        cpu.setRegister($f0, value1);
        cpu.setRegister($f1, value2);
        simulate("c.le.s", $f0.number, $f1.number);
        assertRegister(0b1, cpu, FCCR);
    }

    // FCC0 is set before, so it has to be cleared
    // value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x40000000 | 0x3f800000", // 2 and 1: greater
            "0x7fbfffff | 0x3f800000", // NaN is not comparable
            "0x3f800000 | 0x7fbfffff"  // on both sides
    })
    void c_le_sFalse(@Bits int value1, @Bits int value2) throws Exception {
        cpu.setRegister($f0, value1);
        cpu.setRegister($f1, value2);
        cpu.setRegister(FCCR, 0b1);
        simulate("c.le.s", $f0.number, $f1.number);
        assertRegister(0b0, cpu, FCCR);
    }

    // 1 and 1: equal
    // cc | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0 | 0b00000001", // smallest cc
            "1 | 0b00000010",
            "7 | 0b10000000"  // largest cc
    })
    void c_le_sSetsOnlyTheNamedConditionCode(int cc, @Bits int fccr) throws Exception {
        cpu.setRegister($f0, 0x3f800000);
        cpu.setRegister($f1, 0x3f800000);
        cpu.setRegister(FCCR, 0b00000000);
        simulate("c.le.s", cc, $f0.number, $f1.number);
        assertRegister(fccr, cpu, FCCR);
    }

    // 2 and 1: greater
    // cc | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0 | 0b11111110", // smallest cc
            "1 | 0b11111101",
            "7 | 0b01111111"  // largest cc
    })
    void c_le_sClearsOnlyTheNamedConditionCode(int cc, @Bits int fccr) throws Exception {
        cpu.setRegister($f0, 0x40000000);
        cpu.setRegister($f1, 0x3f800000);
        cpu.setRegister(FCCR, 0b11111111);
        simulate("c.le.s", cc, $f0.number, $f1.number);
        assertRegister(fccr, cpu, FCCR);
    }

    // 1 and 2: smaller
    @Test
    void c_le_sNamedConditionCodeTrue() throws Exception {
        cpu.setRegister($f0, 0x3f800000);
        cpu.setRegister($f1, 0x40000000);
        simulate("c.le.s", 1, $f0.number, $f1.number);
        assertRegister(0b10, cpu, FCCR);
    }

    // FCC1 is set before, so it has to be cleared
    // value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x40000000 | 0x3f800000", // 2 and 1: greater
            "0x7fbfffff | 0x3f800000", // NaN is not comparable
            "0x3f800000 | 0x7fbfffff"  // on both sides
    })
    void c_le_sNamedConditionCodeFalse(@Bits int value1, @Bits int value2) throws Exception {
        cpu.setRegister($f0, value1);
        cpu.setRegister($f1, value2);
        cpu.setRegister(FCCR, 0b11);
        simulate("c.le.s", 1, $f0.number, $f1.number);
        assertRegister(0b01, cpu, FCCR);
    }

    // value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x3ff00000_00000000 | 0x3ff00000_00000000", // 1 and 1: equal
            "0x3ff00000_00000001 | 0x3ff00000_00000001", // next double above 1, on both sides
            "0x00000000_00000000 | 0x80000000_00000000"  // 0 and -0 are equal
    })
    void c_eq_dTrue(@Bits long value1, @Bits long value2) throws Exception {
        cpu.setRegisterPair($f2, value1);
        cpu.setRegisterPair($f4, value2);
        simulate("c.eq.d", $f2.number, $f4.number);
        assertRegister(0b1, cpu, FCCR);
    }

    // FCC0 is set before, so it has to be cleared
    // value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x3ff00000_00000000 | 0x40000000_00000000", // 1 and 2: smaller
            "0x40000000_00000000 | 0x3ff00000_00000000", // 2 and 1: greater
            "0x3ff00000_00000001 | 0x3ff00000_00000002", // smaller, only in the low word
            "0x3ff00000_00000002 | 0x3ff00000_00000001", // greater, only in the low word
            "0x7ff7ffff_ffffffff | 0x3ff00000_00000000", // NaN is not comparable
            "0x3ff00000_00000000 | 0x7ff7ffff_ffffffff"  // on both sides
    })
    void c_eq_dFalse(@Bits long value1, @Bits long value2) throws Exception {
        cpu.setRegisterPair($f2, value1);
        cpu.setRegisterPair($f4, value2);
        cpu.setRegister(FCCR, 0b1);
        simulate("c.eq.d", $f2.number, $f4.number);
        assertRegister(0b0, cpu, FCCR);
    }

    // 1 and 1: equal
    // cc | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0 | 0b00000001", // smallest cc
            "1 | 0b00000010",
            "7 | 0b10000000"  // largest cc
    })
    void c_eq_dSetsOnlyTheNamedConditionCode(int cc, @Bits int fccr) throws Exception {
        cpu.setRegisterPair($f2, 0x3ff00000_00000000L);
        cpu.setRegisterPair($f4, 0x3ff00000_00000000L);
        cpu.setRegister(FCCR, 0b00000000);
        simulate("c.eq.d", cc, $f2.number, $f4.number);
        assertRegister(fccr, cpu, FCCR);
    }

    // 1 and 2: smaller
    // cc | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0 | 0b11111110", // smallest cc
            "1 | 0b11111101",
            "7 | 0b01111111"  // largest cc
    })
    void c_eq_dClearsOnlyTheNamedConditionCode(int cc, @Bits int fccr) throws Exception {
        cpu.setRegisterPair($f2, 0x3ff00000_00000000L);
        cpu.setRegisterPair($f4, 0x40000000_00000000L);
        cpu.setRegister(FCCR, 0b11111111);
        simulate("c.eq.d", cc, $f2.number, $f4.number);
        assertRegister(fccr, cpu, FCCR);
    }

    // next double above 1, on both sides
    @Test
    void c_eq_dNamedConditionCodeTrue() throws Exception {
        cpu.setRegisterPair($f2, 0x3ff00000_00000001L);
        cpu.setRegisterPair($f4, 0x3ff00000_00000001L);
        simulate("c.eq.d", 1, $f2.number, $f4.number);
        assertRegister(0b10, cpu, FCCR);
    }

    // FCC1 is set before, so it has to be cleared
    // value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x3ff00000_00000000 | 0x40000000_00000000", // 1 and 2: smaller, only in the high word
            "0x3ff00000_00000001 | 0x3ff00000_00000002", // smaller, only in the low word
            "0x3ff00000_00000002 | 0x3ff00000_00000001", // greater, only in the low word
            "0x7ff7ffff_ffffffff | 0x3ff00000_00000000", // NaN is not comparable
            "0x3ff00000_00000000 | 0x7ff7ffff_ffffffff"  // on both sides
    })
    void c_eq_dNamedConditionCodeFalse(@Bits long value1, @Bits long value2) throws Exception {
        cpu.setRegisterPair($f2, value1);
        cpu.setRegisterPair($f4, value2);
        cpu.setRegister(FCCR, 0b11);
        simulate("c.eq.d", 1, $f2.number, $f4.number);
        assertRegister(0b01, cpu, FCCR);
    }

    // 1 and 2: smaller
    @Test
    void c_lt_dTrue() throws Exception {
        cpu.setRegisterPair($f2, 0x3ff00000_00000000L);
        cpu.setRegisterPair($f4, 0x40000000_00000000L);
        simulate("c.lt.d", $f2.number, $f4.number);
        assertRegister(0b1, cpu, FCCR);
    }

    // smaller, only in the low word
    @Test
    void c_lt_dTrueByTheLowWord() throws Exception {
        cpu.setRegisterPair($f2, 0x3ff00000_00000001L);
        cpu.setRegisterPair($f4, 0x3ff00000_00000002L);
        simulate("c.lt.d", $f2.number, $f4.number);
        assertRegister(0b1, cpu, FCCR);
    }

    // FCC0 is set before, so it has to be cleared
    // value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x3ff00000_00000000 | 0x3ff00000_00000000", // 1 and 1: equal
            "0x40000000_00000000 | 0x3ff00000_00000000", // 2 and 1: greater
            "0x00000000_00000000 | 0x80000000_00000000", // 0 and -0 are equal
            "0x3ff00000_00000002 | 0x3ff00000_00000001", // greater, only in the low word
            "0x7ff7ffff_ffffffff | 0x3ff00000_00000000", // NaN is not comparable
            "0x3ff00000_00000000 | 0x7ff7ffff_ffffffff"  // on both sides
    })
    void c_lt_dFalse(@Bits long value1, @Bits long value2) throws Exception {
        cpu.setRegisterPair($f2, value1);
        cpu.setRegisterPair($f4, value2);
        cpu.setRegister(FCCR, 0b1);
        simulate("c.lt.d", $f2.number, $f4.number);
        assertRegister(0b0, cpu, FCCR);
    }

    // 1 and 2: smaller
    // cc | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0 | 0b00000001", // smallest cc
            "1 | 0b00000010",
            "7 | 0b10000000"  // largest cc
    })
    void c_lt_dSetsOnlyTheNamedConditionCode(int cc, @Bits int fccr) throws Exception {
        cpu.setRegisterPair($f2, 0x3ff00000_00000000L);
        cpu.setRegisterPair($f4, 0x40000000_00000000L);
        cpu.setRegister(FCCR, 0b00000000);
        simulate("c.lt.d", cc, $f2.number, $f4.number);
        assertRegister(fccr, cpu, FCCR);
    }

    // 1 and 1: equal
    // cc | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0 | 0b11111110", // smallest cc
            "1 | 0b11111101",
            "7 | 0b01111111"  // largest cc
    })
    void c_lt_dClearsOnlyTheNamedConditionCode(int cc, @Bits int fccr) throws Exception {
        cpu.setRegisterPair($f2, 0x3ff00000_00000000L);
        cpu.setRegisterPair($f4, 0x3ff00000_00000000L);
        cpu.setRegister(FCCR, 0b11111111);
        simulate("c.lt.d", cc, $f2.number, $f4.number);
        assertRegister(fccr, cpu, FCCR);
    }

    // value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x3ff00000_00000000 | 0x40000000_00000000", // 1 and 2: smaller, only in the high word
            "0x3ff00000_00000001 | 0x3ff00000_00000002"  // smaller, only in the low word
    })
    void c_lt_dNamedConditionCodeTrue(@Bits long value1, @Bits long value2) throws Exception {
        cpu.setRegisterPair($f2, value1);
        cpu.setRegisterPair($f4, value2);
        simulate("c.lt.d", 1, $f2.number, $f4.number);
        assertRegister(0b10, cpu, FCCR);
    }

    // FCC1 is set before, so it has to be cleared
    // value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x40000000_00000000 | 0x3ff00000_00000000", // 2 and 1: greater, only in the high word
            "0x3ff00000_00000002 | 0x3ff00000_00000001", // greater, only in the low word
            "0x7ff7ffff_ffffffff | 0x3ff00000_00000000", // NaN is not comparable
            "0x3ff00000_00000000 | 0x7ff7ffff_ffffffff"  // on both sides
    })
    void c_lt_dNamedConditionCodeFalse(@Bits long value1, @Bits long value2) throws Exception {
        cpu.setRegisterPair($f2, value1);
        cpu.setRegisterPair($f4, value2);
        cpu.setRegister(FCCR, 0b11);
        simulate("c.lt.d", 1, $f2.number, $f4.number);
        assertRegister(0b01, cpu, FCCR);
    }

    // value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x3ff00000_00000000 | 0x40000000_00000000", // 1 and 2: smaller
            "0x3ff00000_00000000 | 0x3ff00000_00000000", // 1 and 1: equal
            "0x3ff00000_00000001 | 0x3ff00000_00000002", // smaller, only in the low word
            "0x00000000_00000000 | 0x80000000_00000000"  // 0 and -0 are equal
    })
    void c_le_dTrue(@Bits long value1, @Bits long value2) throws Exception {
        cpu.setRegisterPair($f2, value1);
        cpu.setRegisterPair($f4, value2);
        simulate("c.le.d", $f2.number, $f4.number);
        assertRegister(0b1, cpu, FCCR);
    }

    // FCC0 is set before, so it has to be cleared
    // value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x40000000_00000000 | 0x3ff00000_00000000", // 2 and 1: greater
            "0x3ff00000_00000002 | 0x3ff00000_00000001", // greater, only in the low word
            "0x7ff7ffff_ffffffff | 0x3ff00000_00000000", // NaN is not comparable
            "0x3ff00000_00000000 | 0x7ff7ffff_ffffffff"  // on both sides
    })
    void c_le_dFalse(@Bits long value1, @Bits long value2) throws Exception {
        cpu.setRegisterPair($f2, value1);
        cpu.setRegisterPair($f4, value2);
        cpu.setRegister(FCCR, 0b1);
        simulate("c.le.d", $f2.number, $f4.number);
        assertRegister(0b0, cpu, FCCR);
    }

    // 1 and 1: equal
    // cc | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0 | 0b00000001", // smallest cc
            "1 | 0b00000010",
            "7 | 0b10000000"  // largest cc
    })
    void c_le_dSetsOnlyTheNamedConditionCode(int cc, @Bits int fccr) throws Exception {
        cpu.setRegisterPair($f2, 0x3ff00000_00000000L);
        cpu.setRegisterPair($f4, 0x3ff00000_00000000L);
        cpu.setRegister(FCCR, 0b00000000);
        simulate("c.le.d", cc, $f2.number, $f4.number);
        assertRegister(fccr, cpu, FCCR);
    }

    // 2 and 1: greater
    // cc | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0 | 0b11111110", // smallest cc
            "1 | 0b11111101",
            "7 | 0b01111111"  // largest cc
    })
    void c_le_dClearsOnlyTheNamedConditionCode(int cc, @Bits int fccr) throws Exception {
        cpu.setRegisterPair($f2, 0x40000000_00000000L);
        cpu.setRegisterPair($f4, 0x3ff00000_00000000L);
        cpu.setRegister(FCCR, 0b11111111);
        simulate("c.le.d", cc, $f2.number, $f4.number);
        assertRegister(fccr, cpu, FCCR);
    }

    // smaller, only in the low word
    @Test
    void c_le_dNamedConditionCodeTrue() throws Exception {
        cpu.setRegisterPair($f2, 0x3ff00000_00000001L);
        cpu.setRegisterPair($f4, 0x3ff00000_00000002L);
        simulate("c.le.d", 1, $f2.number, $f4.number);
        assertRegister(0b10, cpu, FCCR);
    }

    // FCC1 is set before, so it has to be cleared
    // value1 | value2, the bits of the registers
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x40000000_00000000 | 0x3ff00000_00000000", // 2 and 1: greater, only in the high word
            "0x3ff00000_00000002 | 0x3ff00000_00000001", // greater, only in the low word
            "0x7ff7ffff_ffffffff | 0x3ff00000_00000000", // NaN is not comparable
            "0x3ff00000_00000000 | 0x7ff7ffff_ffffffff"  // on both sides
    })
    void c_le_dNamedConditionCodeFalse(@Bits long value1, @Bits long value2) throws Exception {
        cpu.setRegisterPair($f2, value1);
        cpu.setRegisterPair($f4, value2);
        cpu.setRegister(FCCR, 0b11);
        simulate("c.le.d", 1, $f2.number, $f4.number);
        assertRegister(0b01, cpu, FCCR);
    }
}