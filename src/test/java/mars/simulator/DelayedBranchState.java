package mars.simulator;

import java.util.OptionalInt;

/** Gives the tests access to {@link DelayedBranch}, which is visible only in this package. */
public final class DelayedBranchState {

    private DelayedBranchState() {
    }

    /** where the program continues after the delay slot, empty if the instruction has no delay slot */
    public static OptionalInt getTarget() {
        return DelayedBranch.isRegistered() ? OptionalInt.of(DelayedBranch.getBranchTargetAddress()) : OptionalInt.empty();
    }

    /** the next instruction is in the delay slot of a jump, the target of the jump is 0 */
    public static void setInDelaySlot() {
        DelayedBranch.register(0);
        DelayedBranch.trigger();
    }
}