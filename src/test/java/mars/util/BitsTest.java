package mars.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BitsTest {

    private final Bits.Converter converter = new Bits.Converter();

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x00000000 | 0",
            "0x7fffffff | 2147483647",  // largest value without the sign bit
            "0x80000000 | -2147483648", // only the sign bit
            "0xffffffff | -1"           // all bits set
    })
    void int32Bits(@Bits int bits, int expected) {
        assertEquals(expected, bits);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0b0        | 0",
            "0b10000001 | 129" // the first and the last of 8 bits
    })
    void binaryNumber(@Bits int bits, int expected) {
        assertEquals(expected, bits);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0x00000000_00000000 | 0",
            "0x7fffffff_ffffffff | 9223372036854775807",  // largest value without the sign bit
            "0x80000000_00000000 | -9223372036854775808", // only the sign bit
            "0xffffffff_ffffffff | -1"                    // all bits set
    })
    void long64Bits(@Bits long bits, long expected) {
        assertEquals(expected, bits);
    }

    @Test
    void moreThan32BitsAreRejectedForAnInt() {
        assertThrows(NumberFormatException.class, () -> converter.convert("0x100000000", int.class));
    }

    @Test
    void moreThan64BitsAreRejectedForALong() {
        assertThrows(NumberFormatException.class, () -> converter.convert("0x1_00000000_00000000", long.class));
    }

    // 1000 could be decimal or hexadecimal
    @Test
    void numberWithoutPrefixIsRejected() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> converter.convert("1000", int.class));
        assertEquals("neither a hexadecimal nor a binary number: 1000", error.getMessage());
    }

    @Test
    void otherTypeIsRejected() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> converter.convert("0x1000", short.class));
        assertEquals("@Bits is for int and long, not for short", error.getMessage());
    }
}