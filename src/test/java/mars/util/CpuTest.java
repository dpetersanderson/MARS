package mars.util;

import mars.mips.hardware.Coprocessor0;
import mars.mips.hardware.Coprocessor1;
import mars.mips.hardware.InvalidRegisterAccessException;
import mars.mips.hardware.RegisterFile;
import mars.simulator.DelayedBranchWrapper;
import mars.simulator.Simulator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.OptionalInt;

import static mars.util.Cpu.Cp0.CAUSE;
import static mars.util.Cpu.Fcr.FCCR;
import static mars.util.Cpu.Fpr.$f1;
import static mars.util.Cpu.Fpr.$f2;
import static mars.util.Cpu.Fpr.$f3;
import static mars.util.Cpu.Gpr.$t0;
import static mars.util.Cpu.Special.HI;
import static mars.util.Cpu.Special.LO;
import static mars.util.Cpu.Special.PC;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CpuTest {

    private final Cpu cpu = new Cpu();

    // MARS keeps the state of the cpu in static fields: without a reset a test starts with what the last one left
    @BeforeEach
    void reset() {
        cpu.reset();
    }

    @Test
    void resetFillsTheRegisters() {
        cpu.setRegister($t0, 5);
        cpu.reset();
        assertEquals(0xDEAD_BEEF, cpu.getRegister($t0));
    }

    @Test
    void resetFillsThePc() {
        cpu.setRegister(PC, 0x00400100);
        cpu.reset();
        assertEquals(0xDEAD_BEEF, cpu.getRegister(PC));
    }

    @Test
    void resetClearsTheCauseRegister() {
        cpu.setRegister(CAUSE, 0xDEAD_BEEF);
        cpu.reset();
        assertEquals(0, cpu.getRegister(CAUSE));
    }

    @Test
    void resetFillsTheFloatingPointRegisters() {
        cpu.setRegister($f1, 5);
        cpu.reset();
        assertEquals(0xDEAD_BEEF, cpu.getRegister($f1));
    }

    @Test
    void resetFillsHiAndLo() {
        cpu.setRegister(HI, 5);
        cpu.setRegister(LO, 5);
        cpu.reset();
        assertEquals(0xDEAD_BEEF, cpu.getRegister(HI));
        assertEquals(0xDEAD_BEEF, cpu.getRegister(LO));
    }

    @Test
    void resetClearsTheConditionCodes() {
        cpu.setRegister(FCCR, 0b1111_1111);
        cpu.reset();
        assertEquals(0, cpu.getRegister(FCCR));
    }

    @ParameterizedTest
    @EnumSource(mode = EnumSource.Mode.EXCLUDE, names = "$zero")
    void fillRegistersSetsTheGeneralPurposeRegister(Cpu.Gpr register) {
        cpu.fillRegisters(0xDEAD_BEEF);
        assertEquals(0xDEAD_BEEF, cpu.getRegister(register));
    }

    @ParameterizedTest
    @EnumSource
    void fillRegistersSetsTheFloatingPointRegister(Cpu.Fpr register) {
        cpu.fillRegisters(0xDEAD_BEEF);
        assertEquals(0xDEAD_BEEF, cpu.getRegister(register));
    }

    @Test
    void fillRegistersSetsHiAndLo() {
        cpu.fillRegisters(0xDEAD_BEEF);
        assertEquals(0xDEAD_BEEF, cpu.getRegister(HI));
        assertEquals(0xDEAD_BEEF, cpu.getRegister(LO));
    }

    @Test
    void fillRegistersLeavesThePc() {
        cpu.setRegister(PC, 0x00400100);
        cpu.fillRegisters(0xDEAD_BEEF);
        assertEquals(0x00400100, cpu.getRegister(PC));
    }

    // register | number in the MIPS32 specification
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "BADVADDR | 8",
            "STATUS   | 12",
            "CAUSE    | 13",
            "EPC      | 14"
    })
    void coprocessor0RegisterIsRead(Cpu.Cp0 register, int number) {
        Coprocessor0.updateRegister(number, 0x12345678);
        assertEquals(0x12345678, cpu.getRegister(register));
    }

    // register | number in the MIPS32 specification
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "BADVADDR | 8",
            "STATUS   | 12",
            "CAUSE    | 13",
            "EPC      | 14"
    })
    void coprocessor0RegisterIsSet(Cpu.Cp0 register, int number) {
        cpu.setRegister(register, 0x12345678);
        assertEquals(0x12345678, Coprocessor0.getValue(number));
    }

    @Test
    void hiAndLoAreSetAndRead() {
        cpu.setRegister(HI, 5);
        cpu.setRegister(LO, 7);
        assertEquals(5, cpu.getRegister(HI));
        assertEquals(7, cpu.getRegister(LO));
    }

    // this value is a NaN, a conversion to float and back could replace it by 0x7fc00000
    @Test
    void floatingPointRegisterKeepsAllBits() {
        cpu.setRegister($f1, 0x7f800001);
        assertEquals(0x7f800001, cpu.getRegister($f1));
    }

    // both words have the sign bit
    @Test
    void doubleIsSetInTwoRegisters() throws Exception {
        cpu.setRegisterPair($f2, 0x81234567_89abcdefL);
        assertEquals(0x81234567, cpu.getRegister($f3));
        assertEquals(0x89abcdef, cpu.getRegister($f2));
    }

    // both words have the sign bit
    @Test
    void doubleIsReadFromTwoRegisters() throws Exception {
        cpu.setRegister($f3, 0x81234567);
        cpu.setRegister($f2, 0x89abcdef);
        assertEquals(0x81234567_89abcdefL, cpu.getRegisterPair($f2));
    }

    @Test
    void doubleIsNotReadFromAnOddRegister() {
        assertThrows(InvalidRegisterAccessException.class, () -> cpu.getRegisterPair($f3));
    }

    @Test
    void doubleIsNotSetInAnOddRegister() {
        cpu.setRegister($f3, 0);
        assertThrows(InvalidRegisterAccessException.class, () -> cpu.setRegisterPair($f3, 0x81234567_89abcdefL));
        assertEquals(0, cpu.getRegister($f3));
    }

    @Test
    void fccrIsSetAndRead() {
        cpu.setRegister(FCCR, 0b0111_1110);
        cpu.setRegister(FCCR, 0b1000_0001); // the bits of the first value are gone
        assertEquals(0b1000_0001, cpu.getRegister(FCCR));
    }

    // FCCR has 8 condition codes
    @Test
    void ninthConditionCodeIsRejected() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> cpu.setRegister(FCCR, 0b1_0000_0000));
        assertEquals("more than 8 condition codes: 0b100000000", error.getMessage());
    }

    @ParameterizedTest
    @ValueSource(ints = {0x0040000c, 0}) // 0 is an address, not the absence of a target
    void registeredTargetIsRead(int target) {
        cpu.registerDelaySlot(target);
        assertEquals(OptionalInt.of(target), cpu.getRegisteredTarget());
    }

    // the delay slot is not registered any more but the next instruction, the target stays
    @Test
    void registeredTargetIsReadInTheDelaySlot() {
        cpu.setInDelaySlot(0x0040000c);
        assertEquals(OptionalInt.of(0x0040000c), cpu.getRegisteredTarget());
    }

    @Test
    void branchNotTakenRegistersNoTarget() {
        cpu.registerDelaySlot();
        assertEquals(OptionalInt.empty(), cpu.getRegisteredTarget());
    }

    @Test
    void resetClearsTheRegisteredTarget() {
        cpu.registerDelaySlot(0x0040000c);
        cpu.reset();
        assertEquals(OptionalInt.empty(), cpu.getRegisteredTarget());
    }

    @Test
    void registeredDelaySlotIsRead() {
        cpu.registerDelaySlot();
        assertTrue(cpu.isDelaySlotRegistered());
    }

    @Test
    void registeredDelaySlotWithATargetIsRead() {
        cpu.registerDelaySlot(0x0040000c);
        assertTrue(cpu.isDelaySlotRegistered());
    }

    @Test
    void resetClearsTheRegisteredDelaySlot() {
        cpu.registerDelaySlot();
        cpu.reset();
        assertFalse(cpu.isDelaySlotRegistered());
    }

    // registered only: the next instruction is not yet in the delay slot
    @Test
    void registeredDelaySlotIsSet() {
        cpu.registerDelaySlot();
        assertTrue(DelayedBranchWrapper.isRegistered());
        assertFalse(DelayedBranchWrapper.hasBranchTarget());
        assertFalse(Simulator.inDelaySlot());
    }

    @Test
    void registeredDelaySlotWithATargetIsSet() {
        cpu.registerDelaySlot(0x0040000c);
        assertTrue(DelayedBranchWrapper.isRegistered());
        assertEquals(0x0040000c, DelayedBranchWrapper.getBranchTargetAddress());
        assertFalse(Simulator.inDelaySlot());
    }

    // that no target is registered shows the test of a taken branch in this delay slot (BasicBranchExecutionTest)
    @Test
    void delaySlotIsSet() {
        cpu.setInDelaySlot();
        assertTrue(Simulator.inDelaySlot());
    }

    @Test
    void delaySlotWithARegisteredTargetIsSet() {
        cpu.setInDelaySlot(0);
        assertTrue(Simulator.inDelaySlot());
    }

    @Test
    void resetLeavesTheDelaySlot() {
        cpu.setInDelaySlot();
        cpu.reset();
        assertFalse(Simulator.inDelaySlot());
    }

    @Test
    void resetLeavesTheDelaySlotWithARegisteredTarget() {
        cpu.setInDelaySlot(0);
        cpu.reset();
        assertFalse(Simulator.inDelaySlot());
    }

    @ParameterizedTest
    @EnumSource
    void gprIsTheRegisterOfThisNameInMars(Cpu.Gpr register) {
        assertEquals(register.number, RegisterFile.getUserRegister(register.name()).getNumber());
    }

    @ParameterizedTest
    @EnumSource
    void fprIsTheRegisterOfThisNameInMars(Cpu.Fpr register) {
        assertEquals(register.number, Coprocessor1.getRegisterNumber(register.name()));
    }
}