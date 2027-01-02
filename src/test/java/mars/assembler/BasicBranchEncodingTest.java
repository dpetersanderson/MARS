package mars.assembler;

import mars.ProcessingException;
import mars.ProgramStatement;
import mars.util.Format;
import mars.util.MachineCode;
import mars.util.MarsRunner;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static mars.util.ErrorAssertions.assertErrorInLine;
import static mars.util.InstructionFormat.BRANCH;
import static mars.util.InstructionFormat.FLOATING_POINT_BRANCH;
import static mars.util.InstructionFormat.J;
import static mars.util.MachineCodeAssertions.assertMachineCode;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Branches and jumps to a label: machine code that depends on the address of the instruction or its target.
 * Each program has two instructions, the branch or jump and a nop as target or neighbour (assembler only, no simulation).
 * Delayed branching is ON except in one test, so the assembler inserts no nop after the instruction.
 * The pseudo-op assembler is switched off.
 */
class BasicBranchEncodingTest {

    private final MarsRunner runner = new MarsRunner();

    private List<ProgramStatement> assemble(String source) throws ProcessingException {
        runner.setDelayedBranching(true);
        runner.setPseudoInstructions(false);
        runner.reset();
        runner.assemble(source);
        assertEquals(2, runner.statements().size());
        return runner.statements();
    }

    private int machineCode(String instruction) throws ProcessingException {
        return assemble("main: " + instruction + "\nnext: nop").get(0).getBinaryStatement();
    }

    // opcode rs rt/operation offset
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "beq $t1, $t2, next | 000100 01001 01010 0000000000000000",
            "bne $t1, $t2, next | 000101 01001 01010 0000000000000000",
            "bgez $t1, next     | 000001 01001 00001 0000000000000000",
            "bgezal $t1, next   | 000001 01001 10001 0000000000000000",
            "bgtz $t1, next     | 000111 01001 00000 0000000000000000",
            "blez $t1, next     | 000110 01001 00000 0000000000000000",
            "bltz $t1, next     | 000001 01001 00000 0000000000000000",
            "bltzal $t1, next   | 000001 01001 10000 0000000000000000"
    })
    void branchToTheNextInstruction(String instruction, @Format(BRANCH) MachineCode expected) throws Exception {
        assertMachineCode(expected, machineCode(instruction));
    }

    // opcode BC cc nd tf offset
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "bc1t next    | 010001 01000 000 0 1 0000000000000000",
            "bc1t 1, next | 010001 01000 001 0 1 0000000000000000",
            "bc1f next    | 010001 01000 000 0 0 0000000000000000",
            "bc1f 1, next | 010001 01000 001 0 0 0000000000000000"
    })
    void floatingPointBranchToTheNextInstruction(String instruction, @Format(FLOATING_POINT_BRANCH) MachineCode expected) throws Exception {
        assertMachineCode(expected, machineCode(instruction));
    }

    // opcode rs rt/operation offset
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "beq $t1, $t2, main | 000100 01001 01010 1111111111111111",
            "bne $t1, $t2, main | 000101 01001 01010 1111111111111111",
            "bgez $t1, main     | 000001 01001 00001 1111111111111111",
            "bgezal $t1, main   | 000001 01001 10001 1111111111111111",
            "bgtz $t1, main     | 000111 01001 00000 1111111111111111",
            "blez $t1, main     | 000110 01001 00000 1111111111111111",
            "bltz $t1, main     | 000001 01001 00000 1111111111111111",
            "bltzal $t1, main   | 000001 01001 10000 1111111111111111"
    })
    void branchToItself(String instruction, @Format(BRANCH) MachineCode expected) throws Exception {
        assertMachineCode(expected, machineCode(instruction));
    }

    // opcode BC cc nd tf offset
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "bc1t main    | 010001 01000 000 0 1 1111111111111111",
            "bc1t 1, main | 010001 01000 001 0 1 1111111111111111",
            "bc1f main    | 010001 01000 000 0 0 1111111111111111",
            "bc1f 1, main | 010001 01000 001 0 0 1111111111111111"
    })
    void floatingPointBranchToItself(String instruction, @Format(FLOATING_POINT_BRANCH) MachineCode expected) throws Exception {
        assertMachineCode(expected, machineCode(instruction));
    }

    // The setting only changes the execution: the offset counts from the next instruction either way.
    // The execution tests cannot find a wrong offset here if the simulator makes the same mistake.
    // opcode rs rt offset
    @Test
    void branchToItselfWithDelayedBranchingOff() throws Exception {
        runner.setDelayedBranching(false);
        runner.setPseudoInstructions(false);
        runner.reset();
        runner.assemble("main: beq $t1, $t2, main");
        assertMachineCode(new MachineCode(BRANCH, "000100 01001 01010 1111111111111111"), runner.statements().get(0).getBinaryStatement());
    }

    /** main = 0x00400000, next = 0x00400004; the jump target is the word address (byte address / 4) */
    // opcode instr_index
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "j next   | 000010 00000100000000000000000001",
            "j main   | 000010 00000100000000000000000000",
            "jal next | 000011 00000100000000000000000001",
            "jal main | 000011 00000100000000000000000000"
    })
    void jump(String instruction, @Format(J) MachineCode expected) throws Exception {
        assertMachineCode(expected, machineCode(instruction));
    }

    // one register at its limit, the other fields 0; bgezal and bltzal must not use $31, they write it
    // opcode rs rt/operation offset
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "beq $31, $0, next | 000100 11111 00000 0000000000000000",
            "beq $0, $31, next | 000100 00000 11111 0000000000000000",
            "bne $31, $0, next | 000101 11111 00000 0000000000000000",
            "bne $0, $31, next | 000101 00000 11111 0000000000000000",
            "bgez $31, next    | 000001 11111 00001 0000000000000000",
            "bgez $0, next     | 000001 00000 00001 0000000000000000",
            "bgezal $30, next  | 000001 11110 10001 0000000000000000",
            "bgezal $1, next   | 000001 00001 10001 0000000000000000",
            "bgezal $0, next   | 000001 00000 10001 0000000000000000",
            "bgtz $31, next    | 000111 11111 00000 0000000000000000",
            "bgtz $0, next     | 000111 00000 00000 0000000000000000",
            "blez $31, next    | 000110 11111 00000 0000000000000000",
            "blez $0, next     | 000110 00000 00000 0000000000000000",
            "bltz $31, next    | 000001 11111 00000 0000000000000000",
            "bltz $0, next     | 000001 00000 00000 0000000000000000",
            "bltzal $30, next  | 000001 11110 10000 0000000000000000",
            "bltzal $1, next   | 000001 00001 10000 0000000000000000",
            "bltzal $0, next   | 000001 00000 10000 0000000000000000"
    })
    void branchRegisters(String instruction, @Format(BRANCH) MachineCode expected) throws Exception {
        assertMachineCode(expected, machineCode(instruction));
    }

    // condition code at its limit
    // opcode BC cc nd tf offset
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "bc1t 7, next | 010001 01000 111 0 1 0000000000000000",
            "bc1f 7, next | 010001 01000 111 0 0 0000000000000000"
    })
    void floatingPointBranchConditionCode(String instruction, @Format(FLOATING_POINT_BRANCH) MachineCode expected) throws Exception {
        assertMachineCode(expected, machineCode(instruction));
    }

    // offset 32767
    // opcode rs rt/operation offset
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "beq $0, $0, far | 000100 00000 00000 0111111111111111",
            "bne $0, $0, far | 000101 00000 00000 0111111111111111",
            "bgez $0, far    | 000001 00000 00001 0111111111111111",
            "bgezal $0, far  | 000001 00000 10001 0111111111111111",
            "bgtz $0, far    | 000111 00000 00000 0111111111111111",
            "blez $0, far    | 000110 00000 00000 0111111111111111",
            "bltz $0, far    | 000001 00000 00000 0111111111111111",
            "bltzal $0, far  | 000001 00000 10000 0111111111111111"
    })
    void farthestForwardBranch(String instruction, @Format(BRANCH) MachineCode expected) throws Exception {
        assertMachineCode(expected, assemble(".text 0x00400000\nmain: " + instruction + "\n.text 0x00420000\nfar: nop").get(0).getBinaryStatement());
    }

    // offset 32767
    // opcode BC cc nd tf offset
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "bc1t 0, far | 010001 01000 000 0 1 0111111111111111",
            "bc1f 0, far | 010001 01000 000 0 0 0111111111111111"
    })
    void farthestForwardFloatingPointBranch(String instruction, @Format(FLOATING_POINT_BRANCH) MachineCode expected) throws Exception {
        assertMachineCode(expected, assemble(".text 0x00400000\nmain: " + instruction + "\n.text 0x00420000\nfar: nop").get(0).getBinaryStatement());
    }

    // offset -32768
    // opcode rs rt/operation offset
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "beq $0, $0, far | 000100 00000 00000 1000000000000000",
            "bne $0, $0, far | 000101 00000 00000 1000000000000000",
            "bgez $0, far    | 000001 00000 00001 1000000000000000",
            "bgezal $0, far  | 000001 00000 10001 1000000000000000",
            "bgtz $0, far    | 000111 00000 00000 1000000000000000",
            "blez $0, far    | 000110 00000 00000 1000000000000000",
            "bltz $0, far    | 000001 00000 00000 1000000000000000",
            "bltzal $0, far  | 000001 00000 10000 1000000000000000"
    })
    void farthestBackwardBranch(String instruction, @Format(BRANCH) MachineCode expected) throws Exception {
        assertMachineCode(expected, assemble(".text 0x00400000\nfar: nop\n.text 0x0041fffc\nmain: " + instruction).get(1).getBinaryStatement());
    }

    // offset -32768
    // opcode BC cc nd tf offset
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "bc1t 0, far | 010001 01000 000 0 1 1000000000000000",
            "bc1f 0, far | 010001 01000 000 0 0 1000000000000000"
    })
    void farthestBackwardFloatingPointBranch(String instruction, @Format(FLOATING_POINT_BRANCH) MachineCode expected) throws Exception {
        assertMachineCode(expected, assemble(".text 0x00400000\nfar: nop\n.text 0x0041fffc\nmain: " + instruction).get(1).getBinaryStatement());
    }

    // The line of the error shows that the branch is rejected, not the address of its target.
    @Test
    void branchBeyondTheFarthestForwardOffset() {
        assertErrorInLine(2, () -> assemble(".text 0x00400000\nmain: beq $t1, $t2, far\n.text 0x00420004\nfar: nop"));
    }

    @Test
    void branchBeyondTheFarthestBackwardOffset() {
        assertErrorInLine(4, () -> assemble(".text 0x00400000\nfar: nop\n.text 0x00420000\nmain: beq $t1, $t2, far"));
    }

    // every second bit, together with the next table each of the low 20 bits is 0 once and 1 once
    // bit 20 is always 1 in the text segment of MARS, it is 0 in jumpToTheFirstAddressOfTheRegion
    // opcode instr_index
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "j far   | 000010 00000101010101010101010101",
            "jal far | 000011 00000101010101010101010101"
    })
    void jumpToAlternatingBitsStartingWith0(String instruction, @Format(J) MachineCode expected) throws Exception {
        assertMachineCode(expected, assemble(".text 0x00400000\nmain: " + instruction + "\n.text 0x00555554\nfar: nop").get(0).getBinaryStatement());
    }

    // the other bits
    // opcode instr_index
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "j far   | 000010 00000110101010101010101010",
            "jal far | 000011 00000110101010101010101010"
    })
    void jumpToAlternatingBitsStartingWith1(String instruction, @Format(J) MachineCode expected) throws Exception {
        assertMachineCode(expected, assemble(".text 0x00400000\nmain: " + instruction + "\n.text 0x006aaaa8\nfar: nop").get(0).getBinaryStatement());
    }

    // last address of the text segment of MARS: the upper 5 bits of the index stay 0
    // opcode instr_index
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "j far   | 000010 00000111111111111111111111",
            "jal far | 000011 00000111111111111111111111"
    })
    void jumpToTheLastAddressOfTheTextSegment(String instruction, @Format(J) MachineCode expected) throws Exception {
        assertMachineCode(expected, assemble(".text 0x00400000\nmain: " + instruction + "\n.text 0x007ffffc\nfar: nop").get(0).getBinaryStatement());
    }

    // last address of the 256 MB region
    // opcode instr_index
    @Disabled("MARS limits the text segment to 4 MB (Invalid address for text segment)")
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "j far   | 000010 11111111111111111111111111",
            "jal far | 000011 11111111111111111111111111"
    })
    void jumpToTheLastAddressOfTheRegionKnownLimitation(String instruction, @Format(J) MachineCode expected) throws Exception {
        assertMachineCode(expected, assemble(".text 0x00400000\nmain: " + instruction + "\n.text 0x0ffffffc\nfar: nop").get(0).getBinaryStatement());
    }

    // first address of the 256 MB region, the upper 4 bits of the address are not encoded
    // opcode instr_index
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "j far   | 000010 00000000000000000000000000",
            "jal far | 000011 00000000000000000000000000"
    })
    void jumpToTheFirstAddressOfTheRegion(String instruction, @Format(J) MachineCode expected) throws Exception {
        assertMachineCode(expected, assemble(".ktext 0x80000000\nfar: nop\nmain: " + instruction).get(1).getBinaryStatement());
    }

    @Test
    void jumpIntoAnotherRegion() {
        assertErrorInLine(2, () -> assemble(".text\nmain: j far\n.ktext 0x80000000\nfar: nop"));
    }
}