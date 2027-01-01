package mars.util;

import mars.Globals;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;

import java.util.Locale;

import static mars.util.Cpu.Cp0.CAUSE;
import static mars.util.Cpu.Fcr.FCCR;
import static mars.util.Cpu.Fpr.$f1;
import static mars.util.Cpu.Fpr.$f2;
import static mars.util.Cpu.Gpr.$t1;
import static mars.util.Cpu.Special.HI;
import static mars.util.StateAssertions.assertMemory;
import static mars.util.StateAssertions.assertNoRegisteredDelaySlot;
import static mars.util.StateAssertions.assertNoRegisteredTarget;
import static mars.util.StateAssertions.assertRegister;
import static mars.util.StateAssertions.assertRegisterPair;
import static mars.util.StateAssertions.assertRegisteredDelaySlot;
import static mars.util.StateAssertions.assertRegisteredTarget;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StateAssertionsTest {

    private final Cpu cpu = new Cpu();

    @BeforeEach
    void reset() {
        cpu.reset();
        Globals.memory.clear();
    }

    @Test
    void sameContent() {
        cpu.setRegister($t1, -2);
        assertRegister(-2, cpu, $t1);
    }

    @Test
    void differenceInAGeneralPurposeRegister() {
        cpu.setRegister($t1, -2);
        AssertionFailedError error = assertThrows(AssertionFailedError.class, () -> assertRegister(12, cpu, $t1));
        assertEquals("$t1 ==> expected: <0x0000000c (12)> but was: <0xfffffffe (-2)>", error.getMessage());
    }

    // Arabic has other digits
    @Test
    void differenceIsShownInTheSameWayInEveryLanguage() {
        cpu.setRegister($t1, -2);
        Locale language = Locale.getDefault();
        Locale.setDefault(Locale.forLanguageTag("ar-EG-u-nu-arab"));
        try {
            AssertionFailedError error = assertThrows(AssertionFailedError.class, () -> assertRegister(12, cpu, $t1));
            assertEquals("$t1 ==> expected: <0x0000000c (12)> but was: <0xfffffffe (-2)>", error.getMessage());
        } finally {
            Locale.setDefault(language);
        }
    }

    @Test
    void differenceInAFloatingPointRegister() {
        cpu.setRegister($f1, 0x3f800000);
        AssertionFailedError error = assertThrows(AssertionFailedError.class, () -> assertRegister(1, cpu, $f1));
        assertEquals("$f1 ==> expected: <0x00000001 (1)> but was: <0x3f800000 (1065353216)>", error.getMessage());
    }

    @Test
    void differenceInASpecialRegister() {
        cpu.setRegister(HI, 2);
        AssertionFailedError error = assertThrows(AssertionFailedError.class, () -> assertRegister(1, cpu, HI));
        assertEquals("HI ==> expected: <0x00000001 (1)> but was: <0x00000002 (2)>", error.getMessage());
    }

    @Test
    void differenceInACoprocessor0Register() {
        cpu.setRegister(CAUSE, 2);
        AssertionFailedError error = assertThrows(AssertionFailedError.class, () -> assertRegister(1, cpu, CAUSE));
        assertEquals("CAUSE ==> expected: <0x00000001 (1)> but was: <0x00000002 (2)>", error.getMessage());
    }

    @Test
    void sameConditionCodes() {
        cpu.setRegister(FCCR, 0b101);
        assertRegister(0b101, cpu, FCCR);
    }

    @Test
    void differenceInTheConditionCodes() {
        cpu.setRegister(FCCR, 0b101);
        AssertionFailedError error = assertThrows(AssertionFailedError.class, () -> assertRegister(0b1, cpu, FCCR));
        assertEquals("FCCR ==> expected: <0b1> but was: <0b101>", error.getMessage());
    }

    @Test
    void sameDouble() throws Exception {
        cpu.setRegisterPair($f2, 0xbff80000_00000001L);
        assertRegisterPair(0xbff80000_00000001L, cpu, $f2);
    }

    // only the low word is different
    @Test
    void differenceInADouble() throws Exception {
        cpu.setRegisterPair($f2, 0xbff80000_80000001L);
        AssertionFailedError error = assertThrows(AssertionFailedError.class, () -> assertRegisterPair(0xbff80000_00000001L, cpu, $f2));
        assertEquals("double in $f2 ==> expected: <0xbff80000_00000001> but was: <0xbff80000_80000001>", error.getMessage());
    }

    @Test
    void sameMemory() throws Exception {
        Globals.memory.setWord(0x10010004, 5);
        assertMemory(5, 0x10010004);
    }

    @Test
    void differenceInTheMemory() throws Exception {
        Globals.memory.setWord(0x10010004, 5);
        AssertionFailedError error = assertThrows(AssertionFailedError.class, () -> assertMemory(6, 0x10010004));
        assertEquals("memory at 0x10010004 ==> expected: <0x00000006 (6)> but was: <0x00000005 (5)>", error.getMessage());
    }

    @Test
    void sameRegisteredTarget() {
        cpu.registerDelaySlot(0x0040000c);
        assertRegisteredTarget(0x0040000c, cpu);
    }

    @Test
    void differenceInTheRegisteredTarget() {
        cpu.registerDelaySlot(0x0040000c);
        AssertionFailedError error = assertThrows(AssertionFailedError.class, () -> assertRegisteredTarget(0x00400010, cpu));
        assertEquals("registered target ==> expected: <0x00400010> but was: <0x0040000c>", error.getMessage());
    }

    // a branch that is not taken registers a delay slot, but no target
    @Test
    void missingRegisteredTarget() {
        cpu.registerDelaySlot();
        AssertionFailedError error = assertThrows(AssertionFailedError.class, () -> assertRegisteredTarget(0, cpu));
        assertEquals("registered target ==> expected: <0x00000000> but was: <none>", error.getMessage());
    }

    @Test
    void noRegisteredTarget() {
        cpu.registerDelaySlot();
        assertNoRegisteredTarget(cpu);
    }

    // 0 is an address, not the absence of a target
    @Test
    void unexpectedRegisteredTarget() {
        cpu.registerDelaySlot(0);
        AssertionFailedError error = assertThrows(AssertionFailedError.class, () -> assertNoRegisteredTarget(cpu));
        assertEquals("registered target ==> expected: <none> but was: <0x00000000>", error.getMessage());
    }

    @Test
    void registeredDelaySlot() {
        cpu.registerDelaySlot();
        assertRegisteredDelaySlot(cpu);
    }

    @Test
    void registeredDelaySlotWithATarget() {
        cpu.registerDelaySlot(0x0040000c);
        assertRegisteredDelaySlot(cpu);
    }

    @Test
    void missingRegisteredDelaySlot() {
        AssertionFailedError error = assertThrows(AssertionFailedError.class, () -> assertRegisteredDelaySlot(cpu));
        assertEquals("delay slot ==> expected: <registered> but was: <none>", error.getMessage());
    }

    @Test
    void noRegisteredDelaySlot() {
        assertNoRegisteredDelaySlot(cpu);
    }

    // a branch that is not taken registers a delay slot too
    @Test
    void unexpectedRegisteredDelaySlot() {
        cpu.registerDelaySlot();
        AssertionFailedError error = assertThrows(AssertionFailedError.class, () -> assertNoRegisteredDelaySlot(cpu));
        assertEquals("delay slot ==> expected: <none> but was: <registered>", error.getMessage());
    }
}