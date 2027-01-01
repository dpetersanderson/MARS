package mars.mips.instructions;

import mars.Globals;
import mars.util.Bits;
import mars.util.Cpu;
import mars.util.Operands;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.params.aggregator.AggregateWith;
import org.junit.jupiter.params.aggregator.ArgumentsAccessor;
import org.junit.jupiter.params.aggregator.ArgumentsAggregator;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.OptionalInt;

import static mars.Settings.DELAYED_BRANCHING_ENABLED;
import static mars.util.Cpu.Fcr.FCCR;
import static mars.util.Cpu.Gpr.*;
import static mars.util.Cpu.Special.PC;
import static mars.util.InstructionSimulator.simulate;
import static mars.util.StateAssertions.assertNoRegisteredDelaySlot;
import static mars.util.StateAssertions.assertNoRegisteredTarget;
import static mars.util.StateAssertions.assertRegister;
import static mars.util.StateAssertions.assertRegisteredDelaySlot;
import static mars.util.StateAssertions.assertRegisteredTarget;

/**
 * Branches and jumps.
 * The simulator has already moved the pc to the next instruction when it calls the simulation code:
 * a pc of 0x10400004 belongs to an instruction at 0x10400000 and is the address of its delay slot. The tests of branches
 * and jumps run at this pc: its upper 4 bits are not 0, which shows where j and jal take theirs from. It is not in the
 * text segment of MARS; the simulation code does not fetch the instruction.
 * A branch that is taken registers its target, the simulator goes there after the delay slot.
 * A branch that is not taken has a delay slot too, but registers no target.
 * The last operand of a branch is the offset in instructions, the one of j and jal the instr_index.
 * Only the tests with the name ...WithoutDelayedBranching show a setting of MARS, which is described in its help:
 * no delay slot, the instruction changes the pc itself.
 */
class BasicBranchExecutionTest {

    private final Cpu cpu = new Cpu();

    @BeforeEach
    void reset() {
        cpu.reset();
        // a MIPS processor always has a delay slot, in MARS it is a setting
        Globals.getSettings().setBooleanSettingNonPersistent(DELAYED_BRANCHING_ENABLED, true);
    }

    // jalr with a named register links in that one instead of $ra
    @Test
    void jalrDoesNotLinkInRa() throws Exception {
        cpu.setRegister(PC, 0x10400004);
        cpu.setRegister($t2, 0x1040000c);
        simulate("jalr", $t1.number, $t2.number);
        assertRegister(0xDEAD_BEEF, cpu, $ra);
    }

    // Taken branches and jumps, the columns of a Row. The offset of a branch counts from the next instruction.
    // operator | operands | $t1 | $t2 | FCCR | target | link register | return address | return address without delayed branching
    // an empty cell is the value after @BeforeEach, see Row
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            // two registers
            "beq    | $t1,$t2,2  | 0x00000005 | 0x00000005 |            | 0x1040000c |     |            |",            // equal
            "bne    | $t1,$t2,2  | 0x00000005 | 0x00000004 |            | 0x1040000c |     |            |",            // greater, only the lowest bit differs
            "bne    | $t1,$t2,2  | 0x00000004 | 0x00000005 |            | 0x1040000c |     |            |",            // smaller, only the lowest bit differs
            "bne    | $t1,$t2,2  | 0x00000005 | 0x80000005 |            | 0x1040000c |     |            |",            // only the highest bit differs, in the second operand
            "bne    | $t1,$t2,2  | 0x80000005 | 0x00000005 |            | 0x1040000c |     |            |",            // only the highest bit differs, in the first operand
            "beq    | $t1,$t2,-1 | 0x00000005 | 0x00000005 |            | 0x10400000 |     |            |",            // backward: the branch itself is the target
            "bne    | $t1,$t2,-1 | 0x00000005 | 0x00000004 |            | 0x10400000 |     |            |",            // backward
            // one register
            "bgez   | $t1,2      | 0x00000000 |            |            | 0x1040000c |     |            |",            // equal
            "bgez   | $t1,2      | 0x00000001 |            |            | 0x1040000c |     |            |",            // smallest value above 0
            "bgezal | $t1,2      | 0x00000000 |            |            | 0x1040000c | $ra | 0x10400008 | 0x10400004", // equal
            "bgezal | $t1,2      | 0x00000001 |            |            | 0x1040000c | $ra | 0x10400008 | 0x10400004", // smallest value above 0
            "bgtz   | $t1,2      | 0x00000001 |            |            | 0x1040000c |     |            |",            // smallest value above 0
            "blez   | $t1,2      | 0xffffffff |            |            | 0x1040000c |     |            |",            // largest value below 0
            "blez   | $t1,2      | 0x00000000 |            |            | 0x1040000c |     |            |",            // equal
            "blez   | $t1,2      | 0x80000000 |            |            | 0x1040000c |     |            |",            // only the sign bit
            "bltz   | $t1,2      | 0xffffffff |            |            | 0x1040000c |     |            |",            // largest value below 0
            "bltz   | $t1,2      | 0x80000000 |            |            | 0x1040000c |     |            |",            // only the sign bit
            "bltzal | $t1,2      | 0xffffffff |            |            | 0x1040000c | $ra | 0x10400008 | 0x10400004", // largest value below 0
            "bltzal | $t1,2      | 0x80000000 |            |            | 0x1040000c | $ra | 0x10400008 | 0x10400004", // only the sign bit
            "bgez   | $t1,-1     | 0x00000000 |            |            | 0x10400000 |     |            |",            // backward
            "bgezal | $t1,-1     | 0x00000000 |            |            | 0x10400000 | $ra | 0x10400008 | 0x10400004", // backward
            "bgtz   | $t1,-1     | 0x00000001 |            |            | 0x10400000 |     |            |",            // backward
            "blez   | $t1,-1     | 0x00000000 |            |            | 0x10400000 |     |            |",            // backward
            "bltz   | $t1,-1     | 0xffffffff |            |            | 0x10400000 |     |            |",            // backward
            "bltzal | $t1,-1     | 0xffffffff |            |            | 0x10400000 | $ra | 0x10400008 | 0x10400004", // backward
            // the condition code FCC0, the lowest bit
            "bc1f   | 2          |            |            | 0b11111110 | 0x1040000c |     |            |",            // only FCC0 is 0
            "bc1t   | 2          |            |            | 0b00000001 | 0x1040000c |     |            |",            // only FCC0 is 1
            "bc1f   | -1         |            |            | 0b00000000 | 0x10400000 |     |            |",            // backward
            "bc1t   | -1         |            |            | 0b00000001 | 0x10400000 |     |            |",            // backward
            // a named condition code
            "bc1f   | 0,2        |            |            | 0b11111110 | 0x1040000c |     |            |",            // smallest cc: only FCC0 is 0
            "bc1f   | 7,2        |            |            | 0b01111111 | 0x1040000c |     |            |",            // largest cc: only FCC7 is 0
            "bc1t   | 0,2        |            |            | 0b00000001 | 0x1040000c |     |            |",            // smallest cc: only FCC0 is 1
            "bc1t   | 7,2        |            |            | 0b10000000 | 0x1040000c |     |            |",            // largest cc: only FCC7 is 1
            "bc1f   | 1,-1       |            |            | 0b00000000 | 0x10400000 |     |            |",            // backward
            "bc1t   | 1,-1       |            |            | 0b00000010 | 0x10400000 |     |            |",            // backward
            // jumps: the last operand of j and jal is the instr_index; the upper 4 bits of the pc are not 0, so every target
            // of j and jal shows that its upper 4 bits come from the pc
            "j      | 0x00100003 |            |            |            | 0x1040000c |     |            |",            // an ordinary case
            "j      | 0x00000000 |            |            |            | 0x10000000 |     |            |",            // smallest instr_index
            "j      | 0x03ffffff |            |            |            | 0x1ffffffc |     |            |",            // largest instr_index
            "jal    | 0x00100003 |            |            |            | 0x1040000c | $ra | 0x10400008 | 0x10400004", // an ordinary case
            "jal    | 0x00000000 |            |            |            | 0x10000000 | $ra | 0x10400008 | 0x10400004", // smallest instr_index
            "jal    | 0x03ffffff |            |            |            | 0x1ffffffc | $ra | 0x10400008 | 0x10400004", // largest instr_index
            "jr     | $t1        | 0x1040000c |            |            | 0x1040000c |     |            |",
            "jalr   | $t1,$t2    |            | 0x1040000c |            | 0x1040000c | $t1 | 0x10400008 | 0x10400004", // links in the named register
            "jalr   | $t1        | 0x1040000c |            |            | 0x1040000c | $ra | 0x10400008 | 0x10400004"  // links in $ra
    })
    @interface TakenBranchesAndJumps {
    }

    // Branches that are not taken, the columns of a Row: they have no target.
    // operator | operands | $t1 | $t2 | FCCR | target | link register | return address | return address without delayed branching
    // an empty cell is the value after @BeforeEach, see Row
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            // two registers
            "beq    | $t1,$t2,2 | 0x00000005 | 0x00000004 |            |  |     |            |",            // greater, only the lowest bit differs
            "beq    | $t1,$t2,2 | 0x00000004 | 0x00000005 |            |  |     |            |",            // smaller, only the lowest bit differs
            "beq    | $t1,$t2,2 | 0x00000005 | 0x80000005 |            |  |     |            |",            // only the highest bit differs, in the second operand
            "beq    | $t1,$t2,2 | 0x80000005 | 0x00000005 |            |  |     |            |",            // only the highest bit differs, in the first operand
            "bne    | $t1,$t2,2 | 0x00000005 | 0x00000005 |            |  |     |            |",            // equal
            // one register
            "bgez   | $t1,2     | 0xffffffff |            |            |  |     |            |",            // largest value below 0
            "bgez   | $t1,2     | 0x80000000 |            |            |  |     |            |",            // only the sign bit
            "bgezal | $t1,2     | 0xffffffff |            |            |  | $ra | 0x10400008 | 0x10400004", // largest value below 0
            "bgezal | $t1,2     | 0x80000000 |            |            |  | $ra | 0x10400008 | 0x10400004", // only the sign bit
            "bgtz   | $t1,2     | 0xffffffff |            |            |  |     |            |",            // largest value below 0
            "bgtz   | $t1,2     | 0x00000000 |            |            |  |     |            |",            // equal
            "bgtz   | $t1,2     | 0x80000000 |            |            |  |     |            |",            // only the sign bit
            "blez   | $t1,2     | 0x00000001 |            |            |  |     |            |",            // smallest value above 0
            "bltz   | $t1,2     | 0x00000000 |            |            |  |     |            |",            // equal
            "bltz   | $t1,2     | 0x00000001 |            |            |  |     |            |",            // smallest value above 0
            "bltzal | $t1,2     | 0x00000000 |            |            |  | $ra | 0x10400008 | 0x10400004", // equal
            "bltzal | $t1,2     | 0x00000001 |            |            |  | $ra | 0x10400008 | 0x10400004", // smallest value above 0
            // the condition code FCC0, the lowest bit
            "bc1f   | 2         |            |            | 0b00000001 |  |     |            |",            // only FCC0 is 1
            "bc1t   | 2         |            |            | 0b11111110 |  |     |            |",            // only FCC0 is 0
            // a named condition code
            "bc1f   | 0,2       |            |            | 0b00000001 |  |     |            |",            // smallest cc: only FCC0 is 1
            "bc1f   | 7,2       |            |            | 0b10000000 |  |     |            |",            // largest cc: only FCC7 is 1
            "bc1t   | 0,2       |            |            | 0b11111110 |  |     |            |",            // smallest cc: only FCC0 is 0
            "bc1t   | 7,2       |            |            | 0b01111111 |  |     |            |"             // largest cc: only FCC7 is 0
    })
    @interface BranchesNotTaken {
    }

    // no delay slot before the instruction
    @TakenBranchesAndJumps
    void taken(@AggregateWith(Row.Aggregator.class) Row row) throws Exception {
        cpu.setRegister(PC, 0x10400004);
        cpu.setRegister($t1, row.t1);
        cpu.setRegister($t2, row.t2);
        cpu.setRegister(FCCR, row.fccr);
        simulate(row.operator, row.operands);
        assertRegister(0x10400004, cpu, PC);
        assertRegisteredDelaySlot(cpu);
        assertRegisteredTarget(row.target(), cpu);
        assertRegister(row.returnAddress, cpu, row.linkRegister);
    }

    // no delay slot before the instruction
    @BranchesNotTaken
    void notTaken(@AggregateWith(Row.Aggregator.class) Row row) throws Exception {
        cpu.setRegister(PC, 0x10400004);
        cpu.setRegister($t1, row.t1);
        cpu.setRegister($t2, row.t2);
        cpu.setRegister(FCCR, row.fccr);
        simulate(row.operator, row.operands);
        assertRegister(0x10400004, cpu, PC);
        assertRegisteredDelaySlot(cpu);
        assertNoRegisteredTarget(cpu);
        assertRegister(row.returnAddress, cpu, row.linkRegister);
    }

    // delayed branching off, a setting of MARS: no delay slot, the instruction changes the pc itself
    @TakenBranchesAndJumps
    void takenWithoutDelayedBranching(@AggregateWith(Row.Aggregator.class) Row row) throws Exception {
        Globals.getSettings().setBooleanSettingNonPersistent(DELAYED_BRANCHING_ENABLED, false);
        cpu.setRegister(PC, 0x10400004);
        cpu.setRegister($t1, row.t1);
        cpu.setRegister($t2, row.t2);
        cpu.setRegister(FCCR, row.fccr);
        simulate(row.operator, row.operands);
        assertRegister(row.target(), cpu, PC);
        assertNoRegisteredDelaySlot(cpu);
        assertRegister(row.returnAddressWithoutDelayedBranching, cpu, row.linkRegister);
    }

    // delayed branching off, a setting of MARS: the program goes on with the next instruction, not in a delay slot
    @BranchesNotTaken
    void notTakenWithoutDelayedBranching(@AggregateWith(Row.Aggregator.class) Row row) throws Exception {
        Globals.getSettings().setBooleanSettingNonPersistent(DELAYED_BRANCHING_ENABLED, false);
        cpu.setRegister(PC, 0x10400004);
        cpu.setRegister($t1, row.t1);
        cpu.setRegister($t2, row.t2);
        cpu.setRegister(FCCR, row.fccr);
        simulate(row.operator, row.operands);
        assertRegister(0x10400004, cpu, PC);
        assertNoRegisteredDelaySlot(cpu);
        assertRegister(row.returnAddressWithoutDelayedBranching, cpu, row.linkRegister);
    }

    // A branch or jump in a delay slot is UNPREDICTABLE in MIPS32. The next four tests are compatibility tests: MARS
    // behaves as SPIM 8.0 with delayed branches, measured with programs that show the flow and, for a branch that is
    // not taken after one that is not taken, with an exception handler that reads Cause and EPC.

    // In the delay slot of a jump: the taken one registers the delay slot again and keeps the target of the jump,
    // which takes effect one instruction later.
    @TakenBranchesAndJumps
    void takenInADelaySlotWithARegisteredTarget(@AggregateWith(Row.Aggregator.class) Row row) throws Exception {
        cpu.setInDelaySlot(0x00400100);
        cpu.setRegister(PC, 0x10400004);
        cpu.setRegister($t1, row.t1);
        cpu.setRegister($t2, row.t2);
        cpu.setRegister(FCCR, row.fccr);
        simulate(row.operator, row.operands);
        assertRegister(0x10400004, cpu, PC);
        assertRegisteredDelaySlot(cpu);
        assertRegisteredTarget(0x00400100, cpu);
        assertRegister(row.returnAddress, cpu, row.linkRegister);
    }

    // In the delay slot of a branch that is not taken: the taken one registers its target.
    @TakenBranchesAndJumps
    void takenInADelaySlotWithoutARegisteredTarget(@AggregateWith(Row.Aggregator.class) Row row) throws Exception {
        cpu.setInDelaySlot();
        cpu.setRegister(PC, 0x10400004);
        cpu.setRegister($t1, row.t1);
        cpu.setRegister($t2, row.t2);
        cpu.setRegister(FCCR, row.fccr);
        simulate(row.operator, row.operands);
        assertRegister(0x10400004, cpu, PC);
        assertRegisteredDelaySlot(cpu);
        assertRegisteredTarget(row.target(), cpu);
        assertRegister(row.returnAddress, cpu, row.linkRegister);
    }

    // In the delay slot of a jump: the branch registers nothing, the jump takes effect after it.
    @BranchesNotTaken
    void notTakenInADelaySlotWithARegisteredTarget(@AggregateWith(Row.Aggregator.class) Row row) throws Exception {
        cpu.setInDelaySlot(0x00400100);
        cpu.setRegister(PC, 0x10400004);
        cpu.setRegister($t1, row.t1);
        cpu.setRegister($t2, row.t2);
        cpu.setRegister(FCCR, row.fccr);
        simulate(row.operator, row.operands);
        assertRegister(0x10400004, cpu, PC);
        assertNoRegisteredDelaySlot(cpu);
        assertRegisteredTarget(0x00400100, cpu);
        assertRegister(row.returnAddress, cpu, row.linkRegister);
    }

    // In the delay slot of a branch that is not taken: the branch registers nothing, the next instruction is not in a
    // delay slot.
    @BranchesNotTaken
    void notTakenInADelaySlotWithoutARegisteredTarget(@AggregateWith(Row.Aggregator.class) Row row) throws Exception {
        cpu.setInDelaySlot();
        cpu.setRegister(PC, 0x10400004);
        cpu.setRegister($t1, row.t1);
        cpu.setRegister($t2, row.t2);
        cpu.setRegister(FCCR, row.fccr);
        simulate(row.operator, row.operands);
        assertRegister(0x10400004, cpu, PC);
        assertNoRegisteredDelaySlot(cpu);
        assertNoRegisteredTarget(cpu);
        assertRegister(row.returnAddress, cpu, row.linkRegister);
    }

    /**
     * A row of the tables of branches and jumps: the instruction with its inputs and the values it has to produce
     * whatever the state of the delayed branch is. The columns: operator | operands | $t1 | $t2 | FCCR |
     * target (empty: not taken) | link register | return address | return address without delayed branching.
     * An empty cell is the value after @BeforeEach: $t1 and $t2 are 0xDEAD_BEEF, the instruction does not read them;
     * FCCR is 0; the link register is $ra and the return addresses are 0xDEAD_BEEF, the instruction does not link.
     * An empty target is none: the branch is not taken.
     */
    static final class Row {
        final String operator;
        final int[] operands;
        final int t1;
        final int t2;
        final int fccr;
        private final OptionalInt target;
        final Cpu.Gpr linkRegister;
        final int returnAddress;
        final int returnAddressWithoutDelayedBranching;

        private Row(ArgumentsAccessor columns) {
            Bits.Converter bits = new Bits.Converter();
            operator = columns.getString(0);
            operands = (int[]) new Operands.Converter().convert(columns.getString(1), int[].class);
            t1 = bitsOr(columns.getString(2), 0xDEAD_BEEF);
            t2 = bitsOr(columns.getString(3), 0xDEAD_BEEF);
            fccr = bitsOr(columns.getString(4), 0);
            String targetColumn = columns.getString(5);
            target = targetColumn == null ? OptionalInt.empty() : OptionalInt.of((int) bits.convert(targetColumn, int.class));
            String linkColumn = columns.getString(6);
            linkRegister = linkColumn == null ? $ra : Cpu.Gpr.valueOf(linkColumn);
            returnAddress = bitsOr(columns.getString(7), 0xDEAD_BEEF);
            returnAddressWithoutDelayedBranching = bitsOr(columns.getString(8), 0xDEAD_BEEF);
        }

        /** The bits of a cell, or the value after @BeforeEach if it is empty. */
        private static int bitsOr(String column, int empty) {
            return column == null ? empty : (int) new Bits.Converter().convert(column, int.class);
        }

        /** The target of a taken branch or jump. */
        int target() {
            return target.orElseThrow(() -> new IllegalStateException("a branch that is not taken has no target: " + operator));
        }

        static final class Aggregator implements ArgumentsAggregator {
            @Override
            public Object aggregateArguments(ArgumentsAccessor columns, ParameterContext context) {
                if (columns.size() != 9)
                    throw new IllegalArgumentException("a row has 9 columns, not " + columns.size() + ": " + columns.toList());
                return new Row(columns);
            }
        }
    }
}
