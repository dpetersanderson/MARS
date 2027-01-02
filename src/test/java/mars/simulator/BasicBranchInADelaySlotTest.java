package mars.simulator;

import mars.util.MarsRunner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static mars.util.Cpu.Gpr.$s0;
import static mars.util.StateAssertions.assertRegister;

/**
 * A branch that is not taken next to another branch or jump: one of them is in the delay slot of the other. Whole
 * programs, with assembler and simulator, delayed branching is ON.
 * MIPS32 does not define a branch in a delay slot (UNPREDICTABLE). In these cases MARS before branches that are not
 * taken got a delay slot and a classic pipeline, in which a jump takes effect after one more instruction, agree: the
 * branch that is not taken changes nothing, the other one decides where the program goes on.
 * Expected values: that common behaviour.
 */
class BasicBranchInADelaySlotTest {

    private final MarsRunner runner = new MarsRunner();

    @BeforeEach
    void reset() {
        runner.setDelayedBranching(true);
        runner.reset();
    }

    // both are not taken: the instruction behind them runs once
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "bne $0, $0, end | bne $0, $0, end",
            "bltzal $0, end  | bltzal $0, end"
    })
    void branchNotTakenAfterABranchNotTaken(String first, String second) throws Exception {
        runner.assemble(first + "\n"
                + second + "\n" // in the delay slot of the first
                + "addiu $s0, $s0, 1\n"
                + "end: li $v0, 10\n"
                + "syscall");
        runner.run();
        assertRegister(1, runner.cpu(), $s0);
    }

    // the second one jumps after its delay slot
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "bne $0, $0, end    | beq $0, $0, target",
            "bne $0, $0, end    | bgezal $0, target",
            "bne $0, $0, end    | j target",
            "bne $0, $0, end    | jal target",
            "bne $0, $0, end    | jr $t0",
            "bne $0, $0, end    | jalr $t0",
            "bltzal $0, end     | j target"
    })
    void takenBranchAfterABranchNotTaken(String first, String second) throws Exception {
        runner.assemble("la $t0, target\n"
                + first + "\n"
                + second + "\n" // in the delay slot of the first
                + "addiu $s0, $s0, 1\n" // delay slot of the second
                + "end: li $v0, 10\n"
                + "syscall\n"
                + "target: addiu $s0, $s0, 10\n"
                + "li $v0, 10\n"
                + "syscall");
        runner.run();
        assertRegister(11, runner.cpu(), $s0);
    }

    // the first one jumps after its delay slot, the instruction behind the second one does not run
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "beq $0, $0, target | bne $0, $0, end",
            "bgezal $0, target  | bne $0, $0, end",
            "j target           | bne $0, $0, end",
            "jal target         | bne $0, $0, end",
            "jr $t0             | bne $0, $0, end",
            "jalr $t0           | bne $0, $0, end",
            "j target           | bltzal $0, end"
    })
    void branchNotTakenAfterATakenBranch(String first, String second) throws Exception {
        runner.assemble("la $t0, target\n"
                + first + "\n"
                + second + "\n" // in the delay slot of the first
                + "addiu $s0, $s0, 100\n"
                + "end: li $v0, 10\n"
                + "syscall\n"
                + "target: addiu $s0, $s0, 10\n"
                + "li $v0, 10\n"
                + "syscall");
        runner.run();
        assertRegister(10, runner.cpu(), $s0);
    }
}
