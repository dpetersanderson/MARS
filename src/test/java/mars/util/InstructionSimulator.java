package mars.util;

import mars.Globals;
import mars.mips.hardware.MemoryConfigurations;
import mars.ProcessingException;
import mars.ProgramStatement;
import mars.assembler.TokenList;
import mars.assembler.TokenTypes;
import mars.mips.instructions.BasicInstruction;
import mars.mips.instructions.Instruction;

import java.util.Arrays;
import java.util.List;

/**
 * Executes the simulation code of one real instruction, without assembler and simulator.
 *
 * <pre>
 * cpu.setRegister($t2, 5);
 * cpu.setRegister($t3, 7);
 * simulate("add", $t1.number, $t2.number, $t3.number);
 * cpu.getRegister($t1);  // 12
 * </pre>
 */
public final class InstructionSimulator {

    // MARS has this number of operands in every statement, the ones an instruction does not use are 0
    private static final int OPERANDS_OF_A_STATEMENT = 4;

    static {
        Globals.initialize(false); // creates the instruction set
        // MARS starts with the memory configuration the user has saved, the tests rely on the default addresses
        MemoryConfigurations.setCurrentConfiguration(MemoryConfigurations.getDefaultConfiguration());
    }

    private InstructionSimulator() {
    }

    /** The operands are register numbers and immediates, in the order of the assembler syntax. */
    public static void simulate(String operator, int... operands) throws ProcessingException {
        instruction(operator, operands.length).getSimulationCode().simulate(new StatementWithOperands(operands));
    }

    /** all that the simulation code reads from a statement are its operands */
    private static class StatementWithOperands extends ProgramStatement {
        private final int[] operands;

        StatementWithOperands(int... operands) {
            super(null, "", null, null, null, 0x00400000, 1);
            this.operands = Arrays.copyOf(operands, OPERANDS_OF_A_STATEMENT);
        }

        @Override
        public int[] getOperands() {
            return operands;
        }
    }

    // some instructions have two forms, e.g. movf with and without a condition code
    private static BasicInstruction instruction(String operator, int operandCount) {
        List<Instruction> forms = Globals.instructionSet.matchOperator(operator);
        if (forms != null)
            for (Instruction form : forms)
                if (form instanceof BasicInstruction && operandCount(form) == operandCount)
                    return (BasicInstruction) form;
        throw new IllegalArgumentException("no real instruction " + operator + " with " + operandCount + " operands");
    }

    // MARS does not provide the number of operands, only the example of the instruction, e.g. "lw $t1,-100($t2)"
    private static int operandCount(Instruction instruction) {
        TokenList tokens = instruction.getTokenList();
        int count = 0;
        for (int i = 1; i < tokens.size(); i++) // 0 is the operator
            if (tokens.get(i).getType() != TokenTypes.LEFT_PAREN && tokens.get(i).getType() != TokenTypes.RIGHT_PAREN)
                count++;
        return count;
    }
}