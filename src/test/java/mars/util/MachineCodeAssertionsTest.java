package mars.util;

import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;

import static mars.util.InstructionFormat.I;
import static mars.util.MachineCodeAssertions.assertMachineCode;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MachineCodeAssertionsTest {

    @Test
    void sameMachineCode() {
        assertMachineCode(new MachineCode(I, "100011 01010 01001 0000000001100100"), 0x8d490064);
    }

    @Test
    void differenceNamesTheFields() {
        AssertionFailedError error = assertThrows(AssertionFailedError.class,
                () -> assertMachineCode(new MachineCode(I, "100011 01010 01001 0000000001100100"), 0x8d400065));
        assertEquals("rt, immediate ==> expected: <100011 01010 01001 0000000001100100> but was: <100011 01010 00000 0000000001100101>", error.getMessage());
    }
}