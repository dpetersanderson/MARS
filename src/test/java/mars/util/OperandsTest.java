package mars.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OperandsTest {

    private final Operands.Converter converter = new Operands.Converter();

    @Test
    void registersAreTheirNumbers() {
        assertArrayEquals(new int[]{9, 10, 2}, (int[]) converter.convert("$t1,$t2,2", int[].class));
    }

    @Test
    void numberIsDecimal() {
        assertArrayEquals(new int[]{9, -1}, (int[]) converter.convert("$t1,-1", int[].class));
    }

    @Test
    void numberWithPrefixIsHexadecimal() {
        assertArrayEquals(new int[]{0x03ffffff}, (int[]) converter.convert("0x03ffffff", int[].class));
    }

    // $t10 looks like a register, but MIPS has none with that name
    @Test
    void unknownRegisterIsRejected() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> converter.convert("$t10", int[].class));
        assertEquals("unknown register: $t10", error.getMessage());
    }
}
