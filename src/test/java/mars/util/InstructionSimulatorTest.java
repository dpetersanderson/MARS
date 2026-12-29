package mars.util;

import mars.Globals;
import mars.ProcessingException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static mars.util.Cpu.Cp0.CAUSE;
import static mars.util.Cpu.Fcr.FCCR;
import static mars.util.Cpu.Fpr.$f2;
import static mars.util.Cpu.Fpr.$f3;
import static mars.util.Cpu.Fpr.$f4;
import static mars.util.Cpu.Fpr.$f5;
import static mars.util.Cpu.Gpr.$t1;
import static mars.util.Cpu.Gpr.$t2;
import static mars.util.Cpu.Gpr.$t3;
import static mars.util.InstructionSimulator.simulate;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InstructionSimulatorTest {

    private final Cpu cpu = new Cpu();

    @BeforeEach
    void reset() {
        cpu.reset();
        Globals.memory.clear();
    }

    @Test
    void operandsAreInTheOrderOfTheAssemblerSyntax() throws Exception {
        cpu.setRegister($t2, 7);
        cpu.setRegister($t3, 5);
        simulate("sub", $t1.number, $t2.number, $t3.number);
        assertEquals(2, cpu.getRegister($t1));
    }

    // the example of the instruction in MARS is "lw $t1,-100($t2)"
    @Test
    void parenthesesAreNoOperands() throws Exception {
        Globals.memory.setWord(0x10010004, 5);
        cpu.setRegister($t2, 0x10010000);
        simulate("lw", $t1.number, 4, $t2.number);
        assertEquals(5, cpu.getRegister($t1));
    }

    // FCC0 is 1 and FCC1 is 0: only the form with the condition code 1 moves
    @Test
    void formIsChosenByTheNumberOfOperands() throws Exception {
        cpu.setRegister(FCCR, 0b01);
        cpu.setRegister($t2, 7);
        simulate("movf", $t1.number, $t2.number, 1);
        assertEquals(7, cpu.getRegister($t1));
    }

    // the simulation code of sqrt.d reads a third operand, which is always 0 in MARS; 4 -> 2
    @Test
    void unusedOperandsAre0() throws Exception {
        cpu.setRegister($f5, 0x40100000);
        cpu.setRegister($f4, 0x00000000);
        simulate("sqrt.d", $f2.number, $f4.number);
        assertEquals(0x40000000, cpu.getRegister($f3));
    }

    @Test
    void wrongNumberOfOperandsIsRejected() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> simulate("add", 1, 2));
        assertEquals("no real instruction add with 2 operands", error.getMessage());
    }

    @Test
    void unknownInstructionIsRejected() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> simulate("ad", 1, 2, 3));
        assertEquals("no real instruction ad with 3 operands", error.getMessage());
    }

    // li is only a pseudo instruction
    @Test
    void pseudoInstructionIsRejected() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> simulate("li", 1, 2));
        assertEquals("no real instruction li with 2 operands", error.getMessage());
    }

    @Test
    void exceptionOfTheInstructionIsPassedOn() {
        assertThrows(ProcessingException.class, () -> simulate("break"));
        assertEquals(0x24, cpu.getRegister(CAUSE)); // Bp, 9
    }
}