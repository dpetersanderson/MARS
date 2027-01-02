package mars.util;

import mars.Globals;
import mars.mips.hardware.Coprocessor0;
import mars.mips.hardware.Coprocessor1;
import mars.mips.hardware.InvalidRegisterAccessException;
import mars.mips.hardware.RegisterFile;
import mars.simulator.DelayedBranch;
import mars.simulator.DelayedBranchWrapper;

import java.util.Objects;
import java.util.OptionalInt;

/**
 * The state of the processor: registers, pc, coprocessors and pending jump.
 *
 * Known limitation: the state is not in this class, RegisterFile, Coprocessor0, Coprocessor1 and DelayedBranch are
 * singletons in MARS. All instances of Cpu show the same processor, also one from before a {@link MarsRunner#reset()}:
 * get the Cpu from the runner after each reset.
 *
 * To remove the limitation these classes must allow several instances. That is an extensive change, because simulator,
 * instructions, tools and user interface call their static methods directly. Until then this wrapper keeps the
 * singletons out of the tests, so that the tests do not have to change with MARS.
 */
public final class Cpu {

    /** general purpose registers */
    public enum Gpr {
        $zero(0),
        $at(1),
        $v0(2),
        $v1(3),
        $a0(4),
        $a1(5),
        $a2(6),
        $a3(7),
        $t0(8),
        $t1(9),
        $t2(10),
        $t3(11),
        $t4(12),
        $t5(13),
        $t6(14),
        $t7(15),
        $s0(16),
        $s1(17),
        $s2(18),
        $s3(19),
        $s4(20),
        $s5(21),
        $s6(22),
        $s7(23),
        $t8(24),
        $t9(25),
        $k0(26),
        $k1(27),
        $gp(28),
        $sp(29),
        $fp(30),
        $ra(31);

        public final int number;

        Gpr(int number) {
            this.number = number;
        }
    }

    /** floating point registers */
    public enum Fpr {
        $f0(0),
        $f1(1),
        $f2(2),
        $f3(3),
        $f4(4),
        $f5(5),
        $f6(6),
        $f7(7),
        $f8(8),
        $f9(9),
        $f10(10),
        $f11(11),
        $f12(12),
        $f13(13),
        $f14(14),
        $f15(15),
        $f16(16),
        $f17(17),
        $f18(18),
        $f19(19),
        $f20(20),
        $f21(21),
        $f22(22),
        $f23(23),
        $f24(24),
        $f25(25),
        $f26(26),
        $f27(27),
        $f28(28),
        $f29(29),
        $f30(30),
        $f31(31);

        public final int number;

        Fpr(int number) {
            this.number = number;
        }
    }

    /** floating point control registers; MARS has only this one */
    public enum Fcr {
        FCCR
    }

    /** registers of the processor that have no number in the instructions */
    public enum Special {
        PC,
        HI,
        LO
    }

    /** registers of coprocessor 0, identified by number and select; MARS knows only select 0 and ignores it */
    public enum Cp0 {
        BADVADDR(8, 0),
        STATUS(12, 0),
        CAUSE(13, 0),
        EPC(14, 0);

        public final int number;
        final int select;

        Cp0(int number, int select) {
            this.number = number;
            this.select = select;
        }
    }

    // numbers of MARS, not of the MIPS specification
    private static final int HI_NUMBER = 33;
    private static final int LO_NUMBER = 34;

    static {
        Globals.initialize(false); // creates the settings, which MARS reads when a register changes
    }

    /**
     * A known state that no test expects by chance: the general purpose and floating point registers, hi, lo and the
     * pc are 0xDEAD_BEEF, MARS keeps $zero at 0. Coprocessor 0, the condition codes and the delayed branch have the
     * reset values of MARS. It does not depend on a setting or the memory configuration. MARS starts a program in
     * another state, see MarsRunner.
     */
    public void reset() {
        Coprocessor0.resetRegisters();
        Coprocessor1.resetRegisters(); // also the condition codes
        DelayedBranch.clear();
        fillRegisters(0xDEAD_BEEF);
        setRegister(Special.PC, 0xDEAD_BEEF);
    }

    /**
     * Sets the general purpose registers, the floating point registers, hi and lo to a value no test expects by chance.
     * MARS keeps $zero at 0. The pc, coprocessor 0 and the condition codes are not changed.
     */
    public void fillRegisters(int value) {
        for (Gpr register : Gpr.values())
            setRegister(register, value);
        for (Fpr register : Fpr.values())
            setRegister(register, value);
        setRegister(Special.HI, value);
        setRegister(Special.LO, value);
    }

    public void setRegister(Gpr register, int value) {
        RegisterFile.updateRegister(register.number, value);
    }

    public int getRegister(Gpr register) {
        return RegisterFile.getValue(register.number);
    }

    public void setRegister(Fpr register, int bits) {
        Coprocessor1.setRegisterToInt(register.number, bits);
    }

    public int getRegister(Fpr register) {
        return Coprocessor1.getIntFromRegister(register.number);
    }

    /** The two registers of a double: the low word is in the given one, which has an even number, the high word in the next. */
    public void setRegisterPair(Fpr register, long bits) throws InvalidRegisterAccessException {
        Coprocessor1.setRegisterPairToLong(register.number, bits);
    }

    public long getRegisterPair(Fpr register) throws InvalidRegisterAccessException {
        return Coprocessor1.getLongFromRegisterPair(register.number);
    }

    public void setRegister(Special register, int value) {
        switch (register) {
            case PC:
                RegisterFile.initializeProgramCounter(value);
                break;
            case HI:
                RegisterFile.updateRegister(HI_NUMBER, value);
                break;
            case LO:
                RegisterFile.updateRegister(LO_NUMBER, value);
                break;
        }
    }

    public int getRegister(Special register) {
        switch (register) {
            case PC:
                return RegisterFile.getProgramCounter();
            case HI:
                return RegisterFile.getValue(HI_NUMBER);
            case LO:
                return RegisterFile.getValue(LO_NUMBER);
            default:
                throw new AssertionError(register);
        }
    }

    public void setRegister(Cp0 register, int value) {
        Coprocessor0.updateRegister(register.number, value);
    }

    public int getRegister(Cp0 register) {
        return Coprocessor0.getValue(register.number);
    }

    public void setRegister(Fcr register, int value) {
        Objects.requireNonNull(register);
        int count = Coprocessor1.getConditionFlagCount();
        if (value >>> count != 0)
            throw new IllegalArgumentException("more than " + count + " condition codes: 0b" + Integer.toBinaryString(value));
        Coprocessor1.clearConditionFlags();
        for (int bit = 0; bit < count; bit++)
            if ((value & 1 << bit) != 0)
                Coprocessor1.setConditionFlag(bit);
    }

    public int getRegister(Fcr register) {
        Objects.requireNonNull(register);
        return Coprocessor1.getConditionFlags();
    }

    /** The registered target, whether its delay slot is registered or the next instruction is in it; empty if none. */
    public OptionalInt getRegisteredTarget() {
        return DelayedBranchWrapper.hasBranchTarget() ? OptionalInt.of(DelayedBranchWrapper.getBranchTargetAddress()) : OptionalInt.empty();
    }

    /** Whether the instruction registered a delay slot, with or without a target. */
    public boolean isDelaySlotRegistered() {
        return DelayedBranchWrapper.isRegistered();
    }

    /** The instruction registered a delay slot without a target, as a branch that is not taken does. */
    public void registerDelaySlot() {
        DelayedBranch.registerDelay();
    }

    /** The instruction registered a delay slot and the target, as a taken branch or jump does. */
    public void registerDelaySlot(int registeredTarget) {
        DelayedBranch.registerDelay();
        DelayedBranch.registerTarget(registeredTarget);
    }

    /** The next instruction is in the delay slot of a branch that is not taken: no target is registered. */
    public void setInDelaySlot() {
        DelayedBranch.registerDelay();
        DelayedBranchWrapper.trigger();
    }

    /** The next instruction is in the delay slot of a taken branch or jump, which registered the target. */
    public void setInDelaySlot(int registeredTarget) {
        DelayedBranch.registerDelay();
        DelayedBranch.registerTarget(registeredTarget);
        DelayedBranchWrapper.trigger();
    }
}