package mars.util;

import org.junit.jupiter.params.converter.ConvertWith;
import org.junit.jupiter.params.converter.SimpleArgumentConverter;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The operands of an instruction in the table of a parameterized test, as they are written in the instruction:
 * "$t1,$t2,2" are the operands 9, 10 and 2 of InstructionSimulator.simulate. A register is its number, a number is
 * decimal or, as with @Bits, hexadecimal or binary.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@ConvertWith(Operands.Converter.class)
public @interface Operands {

    final class Converter extends SimpleArgumentConverter {

        private final Bits.Converter bits = new Bits.Converter();

        @Override
        public Object convert(Object source, Class<?> targetType) {
            if (targetType != int[].class)
                throw new IllegalArgumentException("@Operands is for int[], not for " + targetType);
            String[] texts = ((String) source).split(",");
            int[] operands = new int[texts.length];
            for (int i = 0; i < texts.length; i++)
                operands[i] = operand(texts[i]);
            return operands;
        }

        private int operand(String text) {
            if (text.startsWith("$")) {
                for (Cpu.Gpr register : Cpu.Gpr.values())
                    if (register.name().equals(text))
                        return register.number;
                throw new IllegalArgumentException("unknown register: " + text);
            }
            if (text.startsWith("0x") || text.startsWith("0b"))
                return (int) bits.convert(text, int.class);
            return Integer.parseInt(text);
        }
    }
}
