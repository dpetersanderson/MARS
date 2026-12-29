package mars.mips.instructions;

import mars.Globals;
import mars.util.Bits;
import mars.util.Cpu;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static mars.Settings.DELAYED_BRANCHING_ENABLED;
import static mars.util.Cpu.Fcr.FCCR;
import static mars.util.Cpu.Gpr.$ra;
import static mars.util.Cpu.Gpr.$t1;
import static mars.util.Cpu.Gpr.$t2;
import static mars.util.Cpu.Special.PC;
import static mars.util.InstructionSimulator.simulate;
import static mars.util.StateAssertions.assertBranchTarget;
import static mars.util.StateAssertions.assertNoBranch;
import static mars.util.StateAssertions.assertRegister;

/**
 * Branches and jumps.
 * The simulator has already moved the pc to the next instruction when it calls the simulation code:
 * a pc of 0x00400004 belongs to an instruction at 0x00400000 and is the address of its delay slot.
 * A branch that is taken registers its target, the simulator goes there after the delay slot.
 * For a branch that is not taken this is the instruction after the delay slot.
 * The last operand of a branch is the offset in instructions, the one of j and jal the instr_index.
 * Only the tests with the name ...WithoutDelayedBranching show a setting of MARS, which is described in its help:
 * no delay slot, the instruction changes the pc itself.
 */
class BasicBranchExecutionTest {

    private final Cpu cpu = new Cpu();

    @BeforeEach
    void reset() {
        cpu.reset();
        cpu.fillRegisters(0xDEAD_BEEF);
        // a MIPS processor always has a delay slot, in MARS it is a setting
        Globals.getSettings().setBooleanSettingNonPersistent(DELAYED_BRANCHING_ENABLED, true);
    }

    // equal
    @Test
    void beqTaken() throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, 5);
        cpu.setRegister($t2, 5);
        simulate("beq", $t1.number, $t2.number, 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x0040000c, cpu);
    }

    // value1 | value2
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x00000005 | 0x00000004", // greater, only the lowest bit differs
            "0x00000004 | 0x00000005", // smaller, only the lowest bit differs
            "0x00000005 | 0x80000005"  // only the highest bit differs
    })
    void beqNotTaken(@Bits int value1, @Bits int value2) throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, value1);
        cpu.setRegister($t2, value2);
        simulate("beq", $t1.number, $t2.number, 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x00400008, cpu);
    }

    // pc | offset in instructions, counted from the next instruction
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x0040000c | 2", // forward
            "0x00400000 | -1" // backward
    })
    void beqWithoutDelayedBranching(int pc, int offset) throws Exception {
        Globals.getSettings().setBooleanSettingNonPersistent(DELAYED_BRANCHING_ENABLED, false);
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, 5);
        cpu.setRegister($t2, 5);
        simulate("beq", $t1.number, $t2.number, offset);
        assertRegister(pc, cpu, PC);
        assertNoBranch(cpu);
    }

    // value1 | value2
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x00000005 | 0x00000004", // greater, only the lowest bit differs
            "0x00000004 | 0x00000005", // smaller, only the lowest bit differs
            "0x00000005 | 0x80000005"  // only the highest bit differs
    })
    void bneTaken(@Bits int value1, @Bits int value2) throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, value1);
        cpu.setRegister($t2, value2);
        simulate("bne", $t1.number, $t2.number, 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x0040000c, cpu);
    }

    // equal
    @Test
    void bneNotTaken() throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, 5);
        cpu.setRegister($t2, 5);
        simulate("bne", $t1.number, $t2.number, 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x00400008, cpu);
    }

    // the program continues with the next instruction, it is not in a delay slot
    @Test
    void bneNotTakenWithoutDelayedBranching() throws Exception {
        Globals.getSettings().setBooleanSettingNonPersistent(DELAYED_BRANCHING_ENABLED, false);
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, 5);
        cpu.setRegister($t2, 5);
        simulate("bne", $t1.number, $t2.number, 2);
        assertRegister(0x00400004, cpu, PC);
        assertNoBranch(cpu);
    }

    @ParameterizedTest
    @ValueSource(ints = {
            0, // equal
            1  // smallest value above 0
    })
    void bgezTaken(int value) throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, value);
        simulate("bgez", $t1.number, 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x0040000c, cpu);
    }

    @ParameterizedTest
    @ValueSource(ints = {
            -1,         // largest value below 0
            -2147483648 // only the sign bit
    })
    void bgezNotTaken(int value) throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, value);
        simulate("bgez", $t1.number, 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x00400008, cpu);
    }

    // taken
    @Test
    void bgezDoesNotLink() throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, 0);
        cpu.setRegister($ra, 0xDEAD_BEEF);
        simulate("bgez", $t1.number, 2);
        assertRegister(0xDEAD_BEEF, cpu, $ra);
    }

    @ParameterizedTest
    @ValueSource(ints = {
            0, // equal
            1  // smallest value above 0
    })
    void bgezalTaken(int value) throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, value);
        simulate("bgezal", $t1.number, 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x0040000c, cpu);
    }

    @ParameterizedTest
    @ValueSource(ints = {
            -1,         // largest value below 0
            -2147483648 // only the sign bit
    })
    void bgezalNotTaken(int value) throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, value);
        simulate("bgezal", $t1.number, 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x00400008, cpu);
    }

    // the return address is behind the delay slot
    @ParameterizedTest
    @ValueSource(ints = {
            0, // taken
            -1 // not taken, links nevertheless
    })
    void bgezalLinks(int value) throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, value);
        simulate("bgezal", $t1.number, 2);
        assertRegister(0x00400008, cpu, $ra);
    }

    // the return address is the next instruction
    @Test
    void bgezalLinksWithoutDelayedBranching() throws Exception {
        Globals.getSettings().setBooleanSettingNonPersistent(DELAYED_BRANCHING_ENABLED, false);
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, 0);
        simulate("bgezal", $t1.number, 2);
        assertRegister(0x00400004, cpu, $ra);
    }

    // smallest value above 0
    @Test
    void bgtzTaken() throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, 1);
        simulate("bgtz", $t1.number, 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x0040000c, cpu);
    }

    @ParameterizedTest
    @ValueSource(ints = {
            -1,         // largest value below 0
            0,          // equal
            -2147483648 // only the sign bit
    })
    void bgtzNotTaken(int value) throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, value);
        simulate("bgtz", $t1.number, 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x00400008, cpu);
    }

    @ParameterizedTest
    @ValueSource(ints = {
            -1,         // largest value below 0
            0,          // equal
            -2147483648 // only the sign bit
    })
    void blezTaken(int value) throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, value);
        simulate("blez", $t1.number, 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x0040000c, cpu);
    }

    // smallest value above 0
    @Test
    void blezNotTaken() throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, 1);
        simulate("blez", $t1.number, 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x00400008, cpu);
    }

    @ParameterizedTest
    @ValueSource(ints = {
            -1,         // largest value below 0
            -2147483648 // only the sign bit
    })
    void bltzTaken(int value) throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, value);
        simulate("bltz", $t1.number, 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x0040000c, cpu);
    }

    @ParameterizedTest
    @ValueSource(ints = {
            0, // equal
            1  // smallest value above 0
    })
    void bltzNotTaken(int value) throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, value);
        simulate("bltz", $t1.number, 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x00400008, cpu);
    }

    // taken
    @Test
    void bltzDoesNotLink() throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, -1);
        cpu.setRegister($ra, 0xDEAD_BEEF);
        simulate("bltz", $t1.number, 2);
        assertRegister(0xDEAD_BEEF, cpu, $ra);
    }

    @ParameterizedTest
    @ValueSource(ints = {
            -1,         // largest value below 0
            -2147483648 // only the sign bit
    })
    void bltzalTaken(int value) throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, value);
        simulate("bltzal", $t1.number, 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x0040000c, cpu);
    }

    @ParameterizedTest
    @ValueSource(ints = {
            0, // equal
            1  // smallest value above 0
    })
    void bltzalNotTaken(int value) throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, value);
        simulate("bltzal", $t1.number, 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x00400008, cpu);
    }

    // the return address is behind the delay slot
    @ParameterizedTest
    @ValueSource(ints = {
            -1, // taken
            0   // not taken, links nevertheless
    })
    void bltzalLinks(int value) throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, value);
        simulate("bltzal", $t1.number, 2);
        assertRegister(0x00400008, cpu, $ra);
    }

    // without a condition code FCC0 is used, the lowest bit
    // only FCC0 is 0
    @Test
    void bc1fTaken() throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister(FCCR, 0b11111110);
        simulate("bc1f", 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x0040000c, cpu);
    }

    // without a condition code FCC0 is used, the lowest bit
    // only FCC0 is 1
    @Test
    void bc1fNotTaken() throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister(FCCR, 0b00000001);
        simulate("bc1f", 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x00400008, cpu);
    }

    // cc | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0 | 0b11111110", // smallest cc: only FCC0 is 0
            "7 | 0b01111111"  // largest cc: only FCC7 is 0
    })
    void bc1fNamedConditionCodeTaken(int cc, @Bits int fccr) throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister(FCCR, fccr);
        simulate("bc1f", cc, 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x0040000c, cpu);
    }

    // cc | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0 | 0b00000001", // smallest cc: only FCC0 is 1
            "7 | 0b10000000"  // largest cc: only FCC7 is 1
    })
    void bc1fNamedConditionCodeNotTaken(int cc, @Bits int fccr) throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister(FCCR, fccr);
        simulate("bc1f", cc, 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x00400008, cpu);
    }

    // without a condition code FCC0 is used, the lowest bit
    // only FCC0 is 1
    @Test
    void bc1tTaken() throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister(FCCR, 0b00000001);
        simulate("bc1t", 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x0040000c, cpu);
    }

    // without a condition code FCC0 is used, the lowest bit
    // only FCC0 is 0
    @Test
    void bc1tNotTaken() throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister(FCCR, 0b11111110);
        simulate("bc1t", 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x00400008, cpu);
    }

    // cc | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0 | 0b00000001", // smallest cc: only FCC0 is 1
            "7 | 0b10000000"  // largest cc: only FCC7 is 1
    })
    void bc1tNamedConditionCodeTaken(int cc, @Bits int fccr) throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister(FCCR, fccr);
        simulate("bc1t", cc, 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x0040000c, cpu);
    }

    // cc | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0 | 0b11111110", // smallest cc: only FCC0 is 0
            "7 | 0b01111111"  // largest cc: only FCC7 is 0
    })
    void bc1tNamedConditionCodeNotTaken(int cc, @Bits int fccr) throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister(FCCR, fccr);
        simulate("bc1t", cc, 2);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x00400008, cpu);
    }

    // target | pc | instr_index
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x0040000c | 0x00400004 | 0x00100003", // an ordinary case
            "0x00000000 | 0x00400004 | 0x00000000", // smallest instr_index
            "0x0ffffffc | 0x00400004 | 0x03ffffff", // largest instr_index
            "0xf040000c | 0xf0400004 | 0x00100003"  // the upper 4 bits come from the pc
    })
    void j(@Bits int target, @Bits int pc, int instrIndex) throws Exception {
        cpu.setRegister(PC, pc);
        simulate("j", instrIndex);
        assertRegister(pc, cpu, PC);
        assertBranchTarget(target, cpu);
    }

    @Test
    void jWithoutDelayedBranching() throws Exception {
        Globals.getSettings().setBooleanSettingNonPersistent(DELAYED_BRANCHING_ENABLED, false);
        cpu.setRegister(PC, 0x00400004);
        simulate("j", 0x00100003);
        assertRegister(0x0040000c, cpu, PC);
        assertNoBranch(cpu);
    }

    @Test
    void jDoesNotLink() throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($ra, 0xDEAD_BEEF);
        simulate("j", 0x00100003);
        assertRegister(0xDEAD_BEEF, cpu, $ra);
    }

    // target | pc | instr_index
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x0040000c | 0x00400004 | 0x00100003", // an ordinary case
            "0x00000000 | 0x00400004 | 0x00000000", // smallest instr_index
            "0x0ffffffc | 0x00400004 | 0x03ffffff", // largest instr_index
            "0xf040000c | 0xf0400004 | 0x00100003"  // the upper 4 bits come from the pc
    })
    void jal(@Bits int target, @Bits int pc, int instrIndex) throws Exception {
        cpu.setRegister(PC, pc);
        simulate("jal", instrIndex);
        assertRegister(pc, cpu, PC);
        assertBranchTarget(target, cpu);
    }

    // the return address is behind the delay slot
    @Test
    void jalLinks() throws Exception {
        cpu.setRegister(PC, 0x00400004);
        simulate("jal", 0x00100003);
        assertRegister(0x00400008, cpu, $ra);
    }

    @Test
    void jr() throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, 0x0040000c);
        simulate("jr", $t1.number);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x0040000c, cpu);
    }

    @Test
    void jrDoesNotLink() throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, 0x0040000c);
        cpu.setRegister($ra, 0xDEAD_BEEF);
        simulate("jr", $t1.number);
        assertRegister(0xDEAD_BEEF, cpu, $ra);
    }

    @Test
    void jalr() throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t2, 0x0040000c);
        simulate("jalr", $t1.number, $t2.number);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x0040000c, cpu);
    }

    // the return address is behind the delay slot
    @Test
    void jalrLinksInTheNamedRegister() throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, 0xDEAD_BEEF);
        cpu.setRegister($t2, 0x0040000c);
        cpu.setRegister($ra, 0xDEAD_BEEF);
        simulate("jalr", $t1.number, $t2.number);
        assertRegister(0x00400008, cpu, $t1);
        assertRegister(0xDEAD_BEEF, cpu, $ra);
    }

    @Test
    void jalrWithImpliedRa() throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, 0x0040000c);
        simulate("jalr", $t1.number);
        assertRegister(0x00400004, cpu, PC);
        assertBranchTarget(0x0040000c, cpu);
    }

    // the return address is behind the delay slot
    @Test
    void jalrWithImpliedRaLinks() throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, 0x0040000c);
        simulate("jalr", $t1.number);
        assertRegister(0x00400008, cpu, $ra);
    }

    // the branch itself is the target, the offset -1 is counted from the next instruction
    // operator | value1 | value2
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "beq | 5 | 5",
            "bne | 5 | 4"
    })
    void branchOnTwoRegistersBackward(String operator, int value1, int value2) throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, value1);
        cpu.setRegister($t2, value2);
        simulate(operator, $t1.number, $t2.number, -1);
        assertBranchTarget(0x00400000, cpu);
    }

    // operator | value that takes the branch
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "bgez   | 0",
            "bgezal | 0",
            "bgtz   | 1",
            "blez   | 0",
            "bltz   | -1",
            "bltzal | -1"
    })
    void branchOnOneRegisterBackward(String operator, int value) throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister($t1, value);
        simulate(operator, $t1.number, -1);
        assertBranchTarget(0x00400000, cpu);
    }

    // operator | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "bc1f | 0b00000000",
            "bc1t | 0b00000001"
    })
    void floatingPointBranchBackward(String operator, @Bits int fccr) throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister(FCCR, fccr);
        simulate(operator, -1);
        assertBranchTarget(0x00400000, cpu);
    }

    // operator | FCCR
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "bc1f | 0b00000000",
            "bc1t | 0b00000010"
    })
    void floatingPointBranchNamedConditionCodeBackward(String operator, @Bits int fccr) throws Exception {
        cpu.setRegister(PC, 0x00400004);
        cpu.setRegister(FCCR, fccr);
        simulate(operator, 1, -1);
        assertBranchTarget(0x00400000, cpu);
    }
}
