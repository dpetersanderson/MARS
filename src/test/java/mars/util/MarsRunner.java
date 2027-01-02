package mars.util;

import mars.ErrorList;
import mars.ErrorMessage;
import mars.Globals;
import mars.MIPSprogram;
import mars.ProcessingException;
import mars.ProgramStatement;
import mars.Settings;
import mars.assembler.SourceLine;
import mars.mips.hardware.Coprocessor0;
import mars.mips.hardware.Coprocessor1;
import mars.mips.hardware.MemoryConfigurations;
import mars.mips.hardware.RegisterFile;
import mars.simulator.Simulator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static mars.util.Cpu.Special.PC;

/**
 * Assembles and runs MIPS source code.
 *
 * <pre>
 * MarsRunner runner = new MarsRunner();
 * runner.reset();
 * runner.assemble("addiu $t0, $t1, 1");
 * runner.cpu().setRegister($t1, 5);
 * runner.run();
 * runner.cpu().getRegister($t0);  // 6
 * </pre>
 *
 * Assembler and runtime errors are the {@link ProcessingException} of MARS, a warning of the assembler is rejected.
 * MARS has only one machine, its state is static: all runners share it, tests must not run in parallel.
 */
public final class MarsRunner {
    private static final int MAX_STEPS = 1_000_000;

    static {
        Globals.initialize(false); // creates the settings
        // MARS starts with the memory configuration the user has saved, the tests rely on the default addresses
        MemoryConfigurations.setCurrentConfiguration(MemoryConfigurations.getDefaultConfiguration());
    }

    private boolean delayedBranching = false;
    private boolean pseudoInstructions = true;
    private boolean resetNeeded = true;

    private Cpu cpu;
    private String source; // of the assembled program
    private boolean sourceHasPseudoInstructions;
    private MIPSprogram program;
    private List<ProgramStatement> statements = Collections.emptyList();

    public void setDelayedBranching(boolean delayedBranching) {
        this.delayedBranching = delayedBranching;
        resetNeeded = true;
    }

    public void setPseudoInstructions(boolean pseudoInstructions) {
        this.pseudoInstructions = pseudoInstructions;
    }

    public Cpu cpu() {
        if (cpu == null)
            throw new IllegalStateException("no cpu before the first reset()");
        return cpu;
    }

    /**
     * Applies delayed branching and provides a new cpu, which can run one program.
     * A program that is already assembled can run again, its data has the initial values.
     */
    public void reset() {
        resetSettings();
        cpu = new Cpu();
        cpu.reset();
        // the state MARS starts a program in, as in its reset: the registers 0, $sp, $gp and the pc from the
        // memory configuration
        RegisterFile.resetRegisters();
        Coprocessor1.resetRegisters();
        Coprocessor0.resetRegisters();
        resetNeeded = false;
        if (source != null)
            assembleAgain();
    }

    public void assemble(String source) throws ProcessingException {
        checkReset();
        // forget the previous program, also if this one has an error
        this.source = null;
        statements = Collections.emptyList();
        load(source, pseudoInstructions);
        this.source = source;
        sourceHasPseudoInstructions = pseudoInstructions;
    }

    /** the assembled statements in address order */
    public List<ProgramStatement> statements() {
        return statements;
    }

    /** runs the assembled program from the current pc until it exits or ends */
    public void run() throws ProcessingException {
        checkReadyToRun();
        resetNeeded = true;
        boolean ended = Simulator.getInstance().simulate(program, cpu.getRegister(PC), MAX_STEPS, new int[0], null);
        if (!ended)
            throw new IllegalStateException("still running after " + MAX_STEPS + " steps");
    }

    private void resetSettings() {
        // Settings.reset cannot be used, as it loads the settings the user has saved in MARS
        for (int i = 0; i < Settings.defaultBooleanSettingsValues.length; i++)
            Globals.getSettings().setBooleanSettingNonPersistent(i, Settings.defaultBooleanSettingsValues[i]);
        Globals.getSettings().setBooleanSettingNonPersistent(Settings.DELAYED_BRANCHING_ENABLED, delayedBranching);
    }

    private void load(String source, boolean pseudoInstructions) throws ProcessingException {
        program = read(source);
        program.tokenize();
        List<MIPSprogram> allFiles = Collections.singletonList(program);
        rejectWarnings(program.assemble(allFiles, pseudoInstructions));
        statements = program.getMachineList();
    }

    // MARS ignores what it warns about, the test would run another program than the one it shows
    private static void rejectWarnings(ErrorList warnings) {
        if (!warnings.getErrorMessages().isEmpty()) {
            ErrorMessage warning = warnings.getErrorMessages().get(0);
            throw new IllegalStateException("warning in line " + warning.getLine() + ": " + warning.getMessage());
        }
    }

    // MARS has no other way to restore the memory a program has changed
    private void assembleAgain() {
        try {
            load(source, sourceHasPseudoInstructions);
        } catch (ProcessingException e) {
            throw new IllegalStateException("the program was assembled without an error before", e);
        }
    }

    private void checkReset() {
        if (resetNeeded)
            throw new IllegalStateException("reset() is missing: the runner is new, a setting was changed or the cpu has already run a program");
    }

    private boolean hasInstructionAt(int address) {
        for (ProgramStatement statement : statements)
            if (statement.getAddress() == address)
                return true;
        return false;
    }

    private void checkReadyToRun() {
        checkReset();
        // MARS ends without an error here, a test would read the registers of a program that never ran
        if (!hasInstructionAt(cpu.getRegister(PC)))
            throw new IllegalStateException("no instruction at " + Binary.intToHexString(cpu.getRegister(PC)));
    }

    /**
     * The tests keep their programs as strings, so that source and expected result can be read in one place.
     * MARS can only load a program from a file, a temporary file per test would be slower and could be left behind.
     */
    private static MIPSprogram read(String source) {
        // never read as a file: without a name the error report of MARS fails with a NullPointerException
        MIPSprogram program = new MIPSprogram() {
            @Override
            public String getFilename() {
                return "test.asm";
            }
        };
        List<SourceLine> lines = new ArrayList<>();
        for (String line : source.split("\n"))
            lines.add(new SourceLine(line, program, lines.size() + 1));
        program.setSourceLineList(lines);
        return program;
    }
}