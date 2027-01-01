package mars.simulator;

/**
 * Gives the tests access to the methods of {@link DelayedBranch} that are visible only in this package, one to one.
 * What the tests make of them is in {@link mars.util.Cpu}.
 */
public final class DelayedBranchWrapper {

    private DelayedBranchWrapper() {
    }

    public static boolean isRegistered() {
        return DelayedBranch.isRegistered();
    }

    public static boolean hasBranchTarget() {
        return DelayedBranch.hasBranchTarget();
    }

    public static int getBranchTargetAddress() {
        return DelayedBranch.getBranchTargetAddress();
    }

    public static void trigger() {
        DelayedBranch.trigger();
    }
}
