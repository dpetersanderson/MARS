package mars.util;

import org.junit.jupiter.params.converter.ConvertWith;
import org.junit.jupiter.params.converter.SimpleArgumentConverter;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Bits in the table of a parameterized test, as a hexadecimal or binary number:
 * an int has the 32 bits of a register or an address, "0x80000000", a long the 64 bits of a double, "0x3ff80000_00000000".
 * Condition codes are easier to read as "0b10000001".
 * JUnit itself converts to an int only up to 0x7fffffff.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@ConvertWith(Bits.Converter.class)
public @interface Bits {

    final class Converter extends SimpleArgumentConverter {

        @Override
        protected Object convert(Object source, Class<?> targetType) {
            String number = (String) source;
            int radix;
            if (number.startsWith("0x"))
                radix = 16;
            else if (number.startsWith("0b"))
                radix = 2;
            else
                throw new IllegalArgumentException("neither a hexadecimal nor a binary number: " + number);
            String digits = number.substring(2).replace("_", "");
            if (targetType == int.class)
                return Integer.parseUnsignedInt(digits, radix);
            if (targetType == long.class)
                return Long.parseUnsignedLong(digits, radix);
            throw new IllegalArgumentException("@Bits is for int and long, not for " + targetType);
        }
    }
}