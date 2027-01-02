package mars.util;

import mars.Globals;
import mars.ProcessingException;
import mars.Settings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import static mars.util.Cpu.Cp0.BADVADDR;
import static mars.util.Cpu.Gpr.$ra;
import static mars.util.Cpu.Gpr.$t0;
import static mars.util.Cpu.Gpr.$t1;
import static mars.util.Cpu.Gpr.$t2;
import static mars.util.Cpu.Special.HI;
import static mars.util.Cpu.Special.LO;
import static mars.util.Cpu.Special.PC;
import static mars.util.ErrorAssertions.assertErrorInLine;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarsRunnerTest {

    private final MarsRunner runner = new MarsRunner();

    private static void assertResetIsMissing(Executable executable) {
        IllegalStateException error = assertThrows(IllegalStateException.class, executable);
        assertEquals("reset() is missing: the runner is new, a setting was changed or the cpu has already run a program", error.getMessage());
    }

    private static void assertNoInstruction(Executable executable) {
        IllegalStateException error = assertThrows(IllegalStateException.class, executable);
        assertEquals("no instruction at 0x00400000", error.getMessage());
    }

    // assemble

    @Test
    void statementsAreInAddressOrder() throws Exception {
        runner.reset();
        runner.assemble(".text 0x00400004\nsub $t1, $t2, $t3\n.text 0x00400000\nadd $t1, $t2, $t3");
        assertEquals(2, runner.statements().size());
        assertEquals(0x00400000, runner.statements().get(0).getAddress());
        assertEquals(0x014b4820, runner.statements().get(0).getBinaryStatement());
        assertEquals(0x00400004, runner.statements().get(1).getAddress());
        assertEquals(0x014b4822, runner.statements().get(1).getBinaryStatement());
    }

    @Test
    void assemblerErrorNamesTheLine() {
        runner.reset();
        assertErrorInLine(2, () -> runner.assemble("nop\nadd $t0, $t1"));
    }

    // MARS only warns about an unknown directive and goes on without the data
    @Test
    void assemblerWarningIsRejected() {
        runner.reset();
        IllegalStateException error = assertThrows(IllegalStateException.class, () -> runner.assemble("nop\n.worrd 5"));
        assertTrue(error.getMessage().startsWith("warning in line 2: "), error.getMessage());
    }

    @Test
    void assemblerErrorNamesTheProgram() {
        runner.reset();
        ProcessingException error = assertThrows(ProcessingException.class, () -> runner.assemble("undefined:\nj nowhere"));
        assertEquals(1, error.errors().getErrorMessages().size());
        assertEquals("test.asm", error.errors().getErrorMessages().get(0).getFilename());
    }

    @Test
    void pseudoInstructionsCanBeSwitchedOff() {
        runner.reset();
        runner.setPseudoInstructions(false);
        assertErrorInLine(1, () -> runner.assemble("li $t0, 1"));
    }

    @Test
    void assembleClearsTheMemory() throws Exception {
        runner.reset();
        Globals.memory.setWord(0x10010000, 0xDEAD_BEEF);
        runner.assemble("nop");
        assertEquals(0, Globals.memory.getWord(0x10010000));
    }

    @Test
    void assembleLeavesTheRegistersAlone() throws Exception {
        runner.reset();
        runner.cpu().setRegister($t0, 5);
        runner.assemble("nop");
        assertEquals(5, runner.cpu().getRegister($t0));
    }

    // run

    @Test
    void registersAreSetAndRead() throws Exception {
        runner.reset();
        runner.assemble("add $t0, $t1, $t2");
        runner.cpu().setRegister($t1, 5);
        runner.cpu().setRegister($t2, 7);
        runner.run();
        assertEquals(12, runner.cpu().getRegister($t0));
    }

    @Test
    void nothingToRunWithoutAProgram() throws Exception {
        runner.reset();
        runner.assemble("nop"); // stays in the memory of MARS
        MarsRunner withoutProgram = new MarsRunner();
        withoutProgram.reset();
        assertNoInstruction(() -> withoutProgram.run());
    }

    @Test
    void nothingToRunAfterAnAssemblerError() throws Exception {
        runner.reset();
        runner.assemble("nop");
        assertThrows(ProcessingException.class, () -> runner.assemble("nop\nadd $t0"));
        assertNoInstruction(() -> runner.run());
    }

    @Test
    void nothingToRunOutsideOfTheProgram() throws Exception {
        runner.reset();
        runner.assemble("nop");
        runner.cpu().setRegister(PC, 0x00400004);
        IllegalStateException error = assertThrows(IllegalStateException.class, () -> runner.run());
        assertEquals("no instruction at 0x00400004", error.getMessage());
    }

    @Test
    void cpuRunsOnlyOneProgram() throws Exception {
        runner.reset();
        runner.assemble("nop\nnop");
        runner.run();
        runner.cpu().setRegister(PC, 0x00400000);
        assertResetIsMissing(() -> runner.run());
    }

    @Test
    void cpuCanBeReadAfterTheRun() throws Exception {
        runner.reset();
        runner.assemble("li $t0, 5");
        runner.run();
        assertEquals(5, runner.cpu().getRegister($t0));
    }

    @Test
    void noCpuBeforeTheFirstReset() {
        IllegalStateException error = assertThrows(IllegalStateException.class, () -> runner.cpu());
        assertEquals("no cpu before the first reset()", error.getMessage());
    }

    @Test
    void hiAndLoAreTheRegistersOfTheProgram() throws Exception {
        runner.reset();
        runner.assemble("mfhi $t0\nmflo $t1");
        runner.cpu().setRegister(HI, 5);
        runner.cpu().setRegister(LO, 7);
        runner.run();
        assertEquals(5, runner.cpu().getRegister($t0));
        assertEquals(7, runner.cpu().getRegister($t1));
    }

    @Test
    void lastRegisterIsRead() throws Exception {
        runner.reset();
        runner.assemble("jal next\nnext: nop");
        runner.run();
        assertEquals(0x00400004, runner.cpu().getRegister($ra));
    }

    @Test
    void delaySlotIsExecuted() throws Exception {
        runner.setDelayedBranching(true);
        runner.reset();
        runner.assemble("j end\nli $t0, 1\nend: nop");
        runner.run();
        assertEquals(1, runner.cpu().getRegister($t0));
    }

    @Test
    void delaySlotIsSkippedWithoutDelayedBranching() throws Exception {
        runner.setDelayedBranching(false);
        runner.reset();
        runner.assemble("j end\nli $t0, 1\nend: nop");
        runner.run();
        assertEquals(0, runner.cpu().getRegister($t0));
    }

    @Test
    void storeToTheTextSegmentIsAnErrorByDefault() throws Exception {
        runner.reset();
        runner.assemble("li $t0, 0x00400000\nsw $zero, 0($t0)");
        assertThrows(ProcessingException.class, () -> runner.run());
        assertEquals(0x00400000, runner.cpu().getRegister(BADVADDR));
    }

    @Test
    void endlessLoopIsStopped() throws Exception {
        runner.reset();
        runner.assemble("loop: j loop");
        IllegalStateException error = assertThrows(IllegalStateException.class, () -> runner.run());
        assertEquals("still running after 1000000 steps", error.getMessage());
    }

    @Test
    void runtimeErrorNamesTheLine() throws Exception {
        runner.reset();
        runner.assemble("nop\naddi $t0, $t1, 1");
        runner.cpu().setRegister($t1, 2147483647);
        assertErrorInLine(2, () -> runner.run());
    }

    @Test
    void registersShowTheStateAtARuntimeError() throws Exception {
        runner.reset();
        runner.assemble("li $t0, 5\naddi $t1, $t1, 1\nli $t0, 6");
        runner.cpu().setRegister($t1, 2147483647);
        assertThrows(ProcessingException.class, () -> runner.run());
        assertEquals(5, runner.cpu().getRegister($t0));
    }

    @Test
    void runStartsAtThePc() throws Exception {
        runner.reset();
        runner.assemble(".text 0x00400100\nli $t0, 1");
        runner.cpu().setRegister(PC, 0x00400100);
        runner.run();
        assertEquals(1, runner.cpu().getRegister($t0));
    }

    // reset

    @Test
    void resetClearsTheRegisters() {
        runner.reset();
        runner.cpu().setRegister($t0, 5);
        runner.reset();
        assertEquals(0, runner.cpu().getRegister($t0));
    }

    @Test
    void resetRestoresTheDefaultSettings() {
        Globals.getSettings().setBooleanSettingNonPersistent(Settings.START_AT_MAIN, true);
        runner.reset();
        assertFalse(Globals.getSettings().getBooleanSetting(Settings.START_AT_MAIN));
    }

    // the program adds 1 to the word 5
    @Test
    void resetRestoresTheDataOfTheProgram() throws Exception {
        runner.reset();
        runner.assemble(".data\nword: .word 5\n.text\nla $t1, word\nlw $t0, 0($t1)\naddiu $t0, $t0, 1\nsw $t0, 0($t1)");
        runner.run();
        runner.reset();
        runner.run();
        assertEquals(6, runner.cpu().getRegister($t0));
    }

    @Test
    void resetDoesNotBringBackAProgramBeforeAnAssemblerError() throws Exception {
        runner.reset();
        runner.assemble("nop");
        assertThrows(ProcessingException.class, () -> runner.assemble("add $t0"));
        runner.reset();
        assertEquals(0, runner.statements().size());
    }

    // li is a pseudo instruction
    @Test
    void switchingOffPseudoInstructionsDoesNotAffectTheAssembledProgram() throws Exception {
        runner.reset();
        runner.assemble("li $t0, 5");
        runner.setPseudoInstructions(false);
        runner.reset();
        runner.run();
        assertEquals(5, runner.cpu().getRegister($t0));
    }

    @Test
    void newRunnerNeedsAReset() {
        assertResetIsMissing(() -> new MarsRunner().assemble("nop"));
    }

    @Test
    void assembleNeedsAResetAfterAChangedSetting() {
        runner.reset();
        runner.setDelayedBranching(true);
        assertResetIsMissing(() -> runner.assemble("nop"));
    }

    @Test
    void runNeedsAResetAfterAChangedSetting() throws Exception {
        runner.reset();
        runner.assemble("nop");
        runner.setDelayedBranching(true);
        assertResetIsMissing(() -> runner.run());
    }
}