package mars.simulator;

import mars.ProcessingException;
import mars.util.MarsRunner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static mars.util.Cpu.Cp0.CAUSE;
import static mars.util.Cpu.Cp0.EPC;
import static mars.util.Cpu.Gpr.$t0;
import static mars.util.StateAssertions.assertRegister;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * What the simulator does with an exception in or behind a delay slot: whole programs, with assembler and simulator.
 * Cause, EPC and Status after an exception in a delay slot are tested with each instruction in mars.mips.instructions.
 * Delayed branching is ON: without it MARS has no delay slot.
 * EPC is the address where the program continues after the exception. For an instruction in a delay slot this is the
 * branch before it, otherwise the branch would be lost.
 * Expected values: MIPS32 specification, not MARS.
 */
class BasicDelaySlotExceptionTest {

    // Cause register: BD (bit 31), 24 bits that are 0 here, ExcCode (bits 6..2) and two bits that are always 0
    private static final int CAUSE_TRAP = 0b0_000000000000000000000000_01101_00; // Tr, 13

    private final MarsRunner runner = new MarsRunner();

    @BeforeEach
    void reset() {
        runner.setDelayedBranching(true);
        runner.reset();
    }

    // the delay slot is only the nop: at the target of the jump EPC is the instruction itself, and BD is 0
    @Test
    void delaySlotEndsAfterOneInstruction() throws Exception {
        runner.assemble("j next\n"
                + "nop\n"
                + "next: teq $0, $0"); // 0x00400008, always traps
        assertThrows(ProcessingException.class, () -> runner.run());
        assertRegister(0x00400008, runner.cpu(), EPC);
        assertRegister(CAUSE_TRAP, runner.cpu(), CAUSE);
    }

    // the jump before the delay slot is pending, but the program continues in the handler
    @Test
    void handlerIsExecutedAfterAnExceptionInADelaySlot() throws Exception {
        runner.assemble("j target\n"
                + "teq $0, $0\n"
                + "target: li $t0, 1\n" // not reached
                + "li $v0, 10\n" // exit
                + "syscall\n"
                + ".ktext 0x80000180\n"
                + "nop\n"
                + "li $t0, 2\n"
                + "li $v0, 10\n" // exit
                + "syscall");
        runner.run();
        assertRegister(2, runner.cpu(), $t0);
    }

    // the handler removes the reason of the trap and returns: the jump is repeated and reaches its target
    @Test
    void jumpIsRepeatedAfterTheExceptionHandler() throws Exception {
        runner.assemble("li $t1, 1\n"
                + "j target\n"
                + "tne $t1, $0\n"
                + "li $t0, 1\n" // not reached
                + "target: addiu $t0, $t0, 2\n"
                + "li $v0, 10\n" // exit
                + "syscall\n"
                + ".ktext 0x80000180\n"
                + "li $t1, 0\n"
                + "eret");
        runner.run();
        assertRegister(2, runner.cpu(), $t0);
    }

    // the handler removes the reason of the trap and returns: the branch is repeated and is not taken again
    @Test
    void branchNotTakenIsRepeatedAfterTheExceptionHandler() throws Exception {
        runner.assemble("li $t1, 1\n"
                + "bne $t2, $0, target\n" // not taken, $t2 is 0
                + "tne $t1, $0\n"
                + "li $t0, 1\n"
                + "target: addiu $t0, $t0, 2\n"
                + "li $v0, 10\n" // exit
                + "syscall\n"
                + ".ktext 0x80000180\n"
                + "li $t1, 0\n"
                + "li $t2, 1\n" // taken when it is repeated, so the repetition is visible
                + "eret");
        runner.run();
        assertRegister(2, runner.cpu(), $t0);
    }
}