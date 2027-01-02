package mars.simulator;

import mars.ProcessingException;
import mars.util.Cpu;
import mars.util.MarsRunner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static mars.util.Cpu.Cp0.BADVADDR;
import static mars.util.Cpu.Cp0.CAUSE;
import static mars.util.Cpu.Cp0.EPC;
import static mars.util.Cpu.Cp0.STATUS;
import static mars.util.Cpu.Gpr.$s0;
import static mars.util.Cpu.Gpr.$t1;
import static mars.util.StateAssertions.assertRegister;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Jumps to an address that is not aligned: the jump itself is executed, the exception is raised when the next instruction
 * is fetched from that address.
 * Delayed branching is OFF, so there is no delay slot.
 * Expected values: MIPS32 specification, not MARS.
 */
class BasicFetchExceptionTest {

    private static final int CAUSE_LOAD_ADDRESS = 0b00100_00; // ExcCode (bits 6..2) AdEL, 4: load or instruction fetch

    // Status register as after the reset, only EXL is set by the exception: IM, 0, UM, 0, ERL, EXL, IE
    private static final int STATUS_WITH_EXL = 0b11111111_000_1_0_0_1_1;

    private final MarsRunner runner = new MarsRunner();

    @BeforeEach
    void reset() {
        runner.reset();
    }

    @Test
    void epcIsTheMisalignedAddress() throws Exception {
        runner.assemble("jr $t1");
        Cpu cpu = runner.cpu();
        cpu.setRegister($t1, 0x00400002);
        assertThrows(ProcessingException.class, () -> runner.run());
        assertRegister(CAUSE_LOAD_ADDRESS, cpu, CAUSE);
        assertRegister(0x00400002, cpu, BADVADDR);
        assertRegister(0x00400002, cpu, EPC);
        assertRegister(STATUS_WITH_EXL, cpu, STATUS);
    }

    // the handler copies EPC and ends the program
    @Test
    void handlerIsExecutedAfterAFetchError() throws Exception {
        runner.assemble("jr $t1\n"
                + ".ktext 0x80000180\n"
                + "mfc0 $s0, $14\n"
                + "ori $v0, $zero, 10\n"
                + "syscall");
        Cpu cpu = runner.cpu();
        cpu.setRegister($t1, 0x00400002);
        runner.run();
        assertRegister(0x00400002, cpu, $s0);
    }

    // EXL is 1 in the handler: EPC still belongs to the program that the handler returns to
    @Test
    void exceptionInTheHandlerKeepsEpc() throws Exception {
        runner.assemble("jr $t1");
        Cpu cpu = runner.cpu();
        cpu.setRegister($t1, 0x00400002);
        cpu.setRegister(STATUS, STATUS_WITH_EXL);
        cpu.setRegister(EPC, 0x00400010);
        assertThrows(ProcessingException.class, () -> runner.run());
        assertRegister(CAUSE_LOAD_ADDRESS, cpu, CAUSE);
        assertRegister(0x00400002, cpu, BADVADDR);
        assertRegister(0x00400010, cpu, EPC);
    }
}
