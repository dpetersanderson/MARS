/**
 * Execution tests: the result of the simulation code of one instruction in the InstructionSet, without assembler and
 * simulator.
 * The general purpose and floating point registers, hi and lo are 0xDEAD_BEEF before each test: this value in a failure
 * means that the instruction did not write its result, or that the test forgot an operand.
 * Expected values: MIPS32 specification, not MARS. Each class names how its values were checked and the exceptions.
 */
package mars.mips.instructions;
