package mars.mips.instructions;

import mars.util.Bits;
import mars.util.Cpu;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static mars.util.Cpu.Fcr.FCCR;
import static mars.util.Cpu.Fpr.$f0;
import static mars.util.Cpu.Fpr.$f1;
import static mars.util.Cpu.Fpr.$f2;
import static mars.util.Cpu.Fpr.$f4;
import static mars.util.Cpu.Gpr.$t1;
import static mars.util.Cpu.Gpr.$t2;
import static mars.util.Cpu.Gpr.$t3;
import static mars.util.InstructionSimulator.simulate;
import static mars.util.StateAssertions.assertRegister;
import static mars.util.StateAssertions.assertRegisterPair;

/**
 * Moves that depend on a register (movn, movz) or on a condition code (movf, movt).
 * The columns of the tables follow the operands of the instruction: destination first, then the sources.
 * Checked with qemu-mips.
 */
class BasicConditionalMoveExecutionTest {

    private final Cpu cpu = new Cpu();

    @BeforeEach
    void reset() {
        cpu.reset();
        cpu.fillRegisters(0xDEAD_BEEF);
    }

    // result | value | condition
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0xDEADBEEF | 7 | 0x00000000", // 0: not moved
            "0x7        | 7 | 0x00000001", // lowest bit: moved
            "0x7        | 7 | 0x80000000"  // only the highest bit: moved
    })
    void movn(@Bits int result, int value, @Bits int condition) throws Exception {
        cpu.setRegister($t1, 0xDEAD_BEEF);
        cpu.setRegister($t2, value);
        cpu.setRegister($t3, condition);
        simulate("movn", $t1.number, $t2.number, $t3.number);
        assertRegister(result, cpu, $t1);
    }

    // result | value | condition
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x7        | 7 | 0x00000000", // 0: moved
            "0xDEADBEEF | 7 | 0x00000001", // lowest bit: not moved
            "0xDEADBEEF | 7 | 0x80000000"  // only the highest bit: not moved
    })
    void movz(@Bits int result, int value, @Bits int condition) throws Exception {
        cpu.setRegister($t1, 0xDEAD_BEEF);
        cpu.setRegister($t2, value);
        cpu.setRegister($t3, condition);
        simulate("movz", $t1.number, $t2.number, $t3.number);
        assertRegister(result, cpu, $t1);
    }

    // result | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x7        | 0b00000010", // moved
            "0xDEADBEEF | 0b00000001"  // not moved
    })
    void movf(@Bits int result, @Bits int fccr) throws Exception {
        cpu.setRegister($t1, 0xDEAD_BEEF);
        cpu.setRegister($t2, 7);
        cpu.setRegister(FCCR, fccr);
        simulate("movf", $t1.number, $t2.number);
        assertRegister(result, cpu, $t1);
    }

    // result | cc | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x7        | 1 | 0b00000001", // moved
            "0xDEADBEEF | 1 | 0b00000010", // not moved
            "0x7        | 0 | 0b11111110", // smallest cc: moved
            "0x7        | 7 | 0b01111111"  // largest cc: moved
    })
    void movfNamedConditionCode(@Bits int result, int cc, @Bits int fccr) throws Exception {
        cpu.setRegister($t1, 0xDEAD_BEEF);
        cpu.setRegister($t2, 7);
        cpu.setRegister(FCCR, fccr);
        simulate("movf", $t1.number, $t2.number, cc);
        assertRegister(result, cpu, $t1);
    }

    // result | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0xDEADBEEF | 0b00000010", // not moved
            "0x7        | 0b00000001"  // moved
    })
    void movt(@Bits int result, @Bits int fccr) throws Exception {
        cpu.setRegister($t1, 0xDEAD_BEEF);
        cpu.setRegister($t2, 7);
        cpu.setRegister(FCCR, fccr);
        simulate("movt", $t1.number, $t2.number);
        assertRegister(result, cpu, $t1);
    }

    // result | cc | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0xDEADBEEF | 1 | 0b00000001", // not moved
            "0x7        | 1 | 0b00000010", // moved
            "0x7        | 0 | 0b00000001", // smallest cc: moved
            "0x7        | 7 | 0b10000000"  // largest cc: moved
    })
    void movtNamedConditionCode(@Bits int result, int cc, @Bits int fccr) throws Exception {
        cpu.setRegister($t1, 0xDEAD_BEEF);
        cpu.setRegister($t2, 7);
        cpu.setRegister(FCCR, fccr);
        simulate("movt", $t1.number, $t2.number, cc);
        assertRegister(result, cpu, $t1);
    }

    // result | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x7        | 0b00000010", // moved
            "0xDEADBEEF | 0b00000001"  // not moved
    })
    void movf_s(@Bits int result, @Bits int fccr) throws Exception {
        cpu.setRegister($f0, 0xDEAD_BEEF);
        cpu.setRegister($f1, 7);
        cpu.setRegister(FCCR, fccr);
        simulate("movf.s", $f0.number, $f1.number);
        assertRegister(result, cpu, $f0);
    }

    // result | cc | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x7        | 1 | 0b00000001", // moved
            "0xDEADBEEF | 1 | 0b00000010", // not moved
            "0x7        | 0 | 0b11111110", // smallest cc: moved
            "0x7        | 7 | 0b01111111"  // largest cc: moved
    })
    void movf_sNamedConditionCode(@Bits int result, int cc, @Bits int fccr) throws Exception {
        cpu.setRegister($f0, 0xDEAD_BEEF);
        cpu.setRegister($f1, 7);
        cpu.setRegister(FCCR, fccr);
        simulate("movf.s", $f0.number, $f1.number, cc);
        assertRegister(result, cpu, $f0);
    }

    // result | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0xDEADBEEF | 0b00000010", // not moved
            "0x7        | 0b00000001"  // moved
    })
    void movt_s(@Bits int result, @Bits int fccr) throws Exception {
        cpu.setRegister($f0, 0xDEAD_BEEF);
        cpu.setRegister($f1, 7);
        cpu.setRegister(FCCR, fccr);
        simulate("movt.s", $f0.number, $f1.number);
        assertRegister(result, cpu, $f0);
    }

    // result | cc | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0xDEADBEEF | 1 | 0b00000001", // not moved
            "0x7        | 1 | 0b00000010", // moved
            "0x7        | 0 | 0b00000001", // smallest cc: moved
            "0x7        | 7 | 0b10000000"  // largest cc: moved
    })
    void movt_sNamedConditionCode(@Bits int result, int cc, @Bits int fccr) throws Exception {
        cpu.setRegister($f0, 0xDEAD_BEEF);
        cpu.setRegister($f1, 7);
        cpu.setRegister(FCCR, fccr);
        simulate("movt.s", $f0.number, $f1.number, cc);
        assertRegister(result, cpu, $f0);
    }

    // result | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x00000008_00000007 | 0b00000010", // moved
            "0xdeadbeef_deadbeef | 0b00000001"  // not moved
    })
    void movf_d(@Bits long result, @Bits int fccr) throws Exception {
        cpu.setRegisterPair($f2, 0xdeadbeef_deadbeefL);
        cpu.setRegisterPair($f4, 0x00000008_00000007L);
        cpu.setRegister(FCCR, fccr);
        simulate("movf.d", $f2.number, $f4.number);
        assertRegisterPair(result, cpu, $f2);
    }

    // result | cc | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x00000008_00000007 | 1 | 0b00000001", // moved
            "0xdeadbeef_deadbeef | 1 | 0b00000010", // not moved
            "0x00000008_00000007 | 0 | 0b11111110", // smallest cc: moved
            "0x00000008_00000007 | 7 | 0b01111111"  // largest cc: moved
    })
    void movf_dNamedConditionCode(@Bits long result, int cc, @Bits int fccr) throws Exception {
        cpu.setRegisterPair($f2, 0xdeadbeef_deadbeefL);
        cpu.setRegisterPair($f4, 0x00000008_00000007L);
        cpu.setRegister(FCCR, fccr);
        simulate("movf.d", $f2.number, $f4.number, cc);
        assertRegisterPair(result, cpu, $f2);
    }

    // result | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0xdeadbeef_deadbeef | 0b00000010", // not moved
            "0x00000008_00000007 | 0b00000001"  // moved
    })
    void movt_d(@Bits long result, @Bits int fccr) throws Exception {
        cpu.setRegisterPair($f2, 0xdeadbeef_deadbeefL);
        cpu.setRegisterPair($f4, 0x00000008_00000007L);
        cpu.setRegister(FCCR, fccr);
        simulate("movt.d", $f2.number, $f4.number);
        assertRegisterPair(result, cpu, $f2);
    }

    // result | cc | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0xdeadbeef_deadbeef | 1 | 0b00000001", // not moved
            "0x00000008_00000007 | 1 | 0b00000010", // moved
            "0x00000008_00000007 | 0 | 0b00000001", // smallest cc: moved
            "0x00000008_00000007 | 7 | 0b10000000"  // largest cc: moved
    })
    void movt_dNamedConditionCode(@Bits long result, int cc, @Bits int fccr) throws Exception {
        cpu.setRegisterPair($f2, 0xdeadbeef_deadbeefL);
        cpu.setRegisterPair($f4, 0x00000008_00000007L);
        cpu.setRegister(FCCR, fccr);
        simulate("movt.d", $f2.number, $f4.number, cc);
        assertRegisterPair(result, cpu, $f2);
    }

    // result | condition
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0xDEADBEEF | 0x00000000", // 0: not moved
            "0x7        | 0x00000001", // lowest bit: moved
            "0x7        | 0x80000000"  // only the highest bit: moved
    })
    void movn_s(@Bits int result, @Bits int condition) throws Exception {
        cpu.setRegister($f0, 0xDEAD_BEEF);
        cpu.setRegister($f1, 7);
        cpu.setRegister($t3, condition);
        simulate("movn.s", $f0.number, $f1.number, $t3.number);
        assertRegister(result, cpu, $f0);
    }

    // result | condition
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x7        | 0x00000000", // 0: moved
            "0xDEADBEEF | 0x00000001", // lowest bit: not moved
            "0xDEADBEEF | 0x80000000"  // only the highest bit: not moved
    })
    void movz_s(@Bits int result, @Bits int condition) throws Exception {
        cpu.setRegister($f0, 0xDEAD_BEEF);
        cpu.setRegister($f1, 7);
        cpu.setRegister($t3, condition);
        simulate("movz.s", $f0.number, $f1.number, $t3.number);
        assertRegister(result, cpu, $f0);
    }

    // result | condition
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0xdeadbeef_deadbeef | 0x00000000", // 0: not moved
            "0x00000008_00000007 | 0x00000001", // lowest bit: moved
            "0x00000008_00000007 | 0x80000000"  // only the highest bit: moved
    })
    void movn_d(@Bits long result, @Bits int condition) throws Exception {
        cpu.setRegisterPair($f2, 0xdeadbeef_deadbeefL);
        cpu.setRegisterPair($f4, 0x00000008_00000007L);
        cpu.setRegister($t3, condition);
        simulate("movn.d", $f2.number, $f4.number, $t3.number);
        assertRegisterPair(result, cpu, $f2);
    }

    // result | condition
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x00000008_00000007 | 0x00000000", // 0: moved
            "0xdeadbeef_deadbeef | 0x00000001", // lowest bit: not moved
            "0xdeadbeef_deadbeef | 0x80000000"  // only the highest bit: not moved
    })
    void movz_d(@Bits long result, @Bits int condition) throws Exception {
        cpu.setRegisterPair($f2, 0xdeadbeef_deadbeefL);
        cpu.setRegisterPair($f4, 0x00000008_00000007L);
        cpu.setRegister($t3, condition);
        simulate("movz.d", $f2.number, $f4.number, $t3.number);
        assertRegisterPair(result, cpu, $f2);
    }
}