package mars.simulator;

/*
Copyright (c) 2003-2007,  Pete Sanderson and Kenneth Vollmar

Developed by Pete Sanderson (psanderson@otterbein.edu)
and Kenneth Vollmar (kenvollmar@missouristate.edu)

Permission is hereby granted, free of charge, to any person obtaining 
a copy of this software and associated documentation files (the 
"Software"), to deal in the Software without restriction, including 
without limitation the rights to use, copy, modify, merge, publish, 
distribute, sublicense, and/or sell copies of the Software, and to 
permit persons to whom the Software is furnished to do so, subject 
to the following conditions:

The above copyright notice and this permission notice shall be 
included in all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, 
EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF 
MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. 
IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR 
ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF 
CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION 
WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.

(MIT license, http://www.opensource.org/licenses/mit-license.html)
 */

import java.util.Objects;

/**
 * Represents a (potential) delayed branch.  Note it is necessary only when
 * delayed branching is enabled.  Here's the protocol for using it:
 *
 * (1) When a branch or jump instruction is executed (its simulate() method in
 * InstructionSet) and delayed branching is enabled, it calls registerDelay(): the
 * next instruction is in its delay slot.  If it is taken, it then calls
 * registerTarget() with the branch target address, but the program counter is NOT
 * set to the branch target address.  A branch that is not taken has no target.
 *
 * (2) At the end of that instruction cycle, the simulate() method in Simulator
 * will detect the registered branch, and set its trigger.  Don't do anything yet
 * because the next instruction cycle is the delay slot and needs to complete.
 *
 * (3) At the end of the next (delay slot) instruction cycle, the simulate()
 * method in Simulator will detect the triggered branch, set the program
 * counter to its target value if it has one, and clear the delayed branch.
 * An exception, the end of the program, a reset and a new program clear it too.
 *
 * The only interesting situation is when the delay slot itself contains a
 * successful branch!  I tried this with SPIM (e.g. beq followed by b) 
 * and it treats it as if nothing was there and continues the delay slot 
 * into the next cycle.  The eventual branch taken is the original one (as one
 * would hope) but in the meantime the first statement following the sequence
 * of successful branches will constitute the delay slot and will be executed!
 * MARS does the same (see registerTarget()).
 *
 * Since only one pending delayed branch can be taken at a time, everything
 * here is done with statics.  The class itself represents the potential branch.
 *
 * @author Pete Sanderson
 * @version June 2007
 **/

public class DelayedBranch {
	// Class states.
	private static final int CLEARED    = 0;
	private static final int REGISTERED = 1;
	private static final int TRIGGERED  = 2;
	private static final int REGISTERED_NO_TARGET  = 3;
	private static final int TRIGGERED_NO_TARGET  = 4;
	
	static class State {
		private final int state;
		private final int branchTargetAddress;

		private State(int state, int branchTargetAddress) {
			this.state = state;
			this.branchTargetAddress = branchTargetAddress;
		}
	}

	// Initially nothing is happening.
	private static int state = CLEARED;
	private static int branchTargetAddress = 0;
	
	// the last recorded State
	private static State cache = null; 


	/**
	 *  Register a delay slot: the next instruction is in the delay slot of the branch or jump that is
	 *  executed.  Every branch and jump calls it, taken or not, in its simulate() method in
	 *  InstructionSet; a taken one then calls registerTarget().
	 *
	 *  Within a delay slot this changes nothing: a branch or jump there is UNPREDICTABLE before
	 *  Release 6, a Reserved Instruction exception in Release 6 (MIPS32 Instruction Set Manual,
	 *  MD00086, Revision 6.06).  So a branch that is not taken changes nothing for the branch or jump
	 *  before it; a taken one registers the delay slot again in registerTarget().
	 */
	public static void registerDelay() {
		if (state == CLEARED) {
			state = REGISTERED_NO_TARGET;
		}
	}


	/**
	 *  Register the target of a taken branch or jump, after registerDelay(): after the delay slot the
	 *  program goes there.  The program counter is NOT set to it.  This is called in the instruction's
	 *  simulated execution (its simulate() method in InstructionSet).
	 *
	 *  @param targetAddress The address to branch to after executing the next instruction
	 */
	public static void registerTarget(int targetAddress) {
		// A branch or jump within a delay slot is UNPREDICTABLE before Release 6, a Reserved
		// Instruction exception in Release 6 (MIPS32 Instruction Set Manual, MD00086, Revision 6.06).

		// To be compatible with SPIM, the delay slot is registered again every time a taken branch or jump
		// is executed. The target is only registered when none is registered yet.
		if (state == REGISTERED_NO_TARGET || state == TRIGGERED_NO_TARGET)
			branchTargetAddress = targetAddress;

		state = REGISTERED;
	}


	/**
	 *  Trigger a registered delay slot, with or without a target.  This is called at the end of the
	 *  MIPS simulator instruction execution cycle (simulate method in Simulator), so a registered 
	 *  branch will be triggered right away.  The next execution cycle will be the
	 *  delay slot and at the end of THAT cycle, the trigger will be detected and the
	 *  branch carried out.  This method has package visibility.
	 *
	 *  Precondition: DelayedBranch.isRegistered()
	 *
	 *  Postcondition: DelayedBranch.isTriggered() && !DelayedBranch.isRegistered()
	 *
	 */
	static void trigger() {
		switch (state) {
			case REGISTERED:
				state = TRIGGERED;
				break;
			case REGISTERED_NO_TARGET:
				state = TRIGGERED_NO_TARGET;
				break;
		}
	}

	/**
	 *  Clear the delayed branch: after the delay slot, whether the program counter was set to the
	 *  target or not, and on an exception, at the end of the program, on a reset or a new program.
	 */
	public static void clear() {
		state = CLEARED;
		branchTargetAddress = 0;
	}

	/**
	 *  Restore the state that an instruction started with, when that instruction is undone.
	 *
	 *  @param oldState the State to restore
	 */
	static void restore(State oldState) {
		Objects.requireNonNull(oldState);
		cache = oldState;
		state = oldState.state;
		branchTargetAddress = oldState.branchTargetAddress;
	}

	/**
	 *  Record the state, to restore it with restore(State) when the instruction that starts now is undone.
	 */
	static State record() {
		if (cacheIsDirty())
			cache = new State(state, branchTargetAddress);
		return cache;
	}

	private static boolean cacheIsDirty() {
		return (cache == null) || (cache.state != state) || (cache.branchTargetAddress != branchTargetAddress);
	}

	/**
	 *  Return registration status.  Is false initially, true after registerDelay() or registerTarget()
	 *  is called but becomes false after trigger() or clear() are called.  This method has package
	 *  visibility.
	 *
	 *  @return true if a delay slot is registered, with or without a target, but not triggered, false otherwise.
	 */

	static boolean isRegistered() {
		return state == REGISTERED || state == REGISTERED_NO_TARGET;
	}

	/**
	 *  Return trigger status.  Is false initially, true after trigger() is called
	 *  but becomes false after clear() is called.  This method has package visibility.
	 *
	 *  @return true if the instruction being executed is in a delay slot, with or without a target, false otherwise.
	 */

	static boolean isTriggered() {
		return state == TRIGGERED || state == TRIGGERED_NO_TARGET;
	}

	/**
	 *  Whether the registered or triggered branch has a target; a branch that is not taken has none.
	 *  This method has package visibility.
	 */
	static boolean hasBranchTarget() {
		return state == REGISTERED || state == TRIGGERED;
	}

	/**
	 *  Return branch target address.  This should be retrieved only to set the program
	 *  counter at the end of the delay slot.  This method has package visibility.
	 *
	 *  Precondition: DelayedBranch.isTriggered() && DelayedBranch.hasBranchTarget()
	 *
	 *  @return Target address of the delayed branch.
	 */
	static int getBranchTargetAddress() {
		return branchTargetAddress;
	}

}  // DelayedBranch