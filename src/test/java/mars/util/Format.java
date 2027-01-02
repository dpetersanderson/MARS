package mars.util;

import org.junit.jupiter.params.converter.AnnotationBasedArgumentConverter;
import org.junit.jupiter.params.converter.ConvertWith;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** The instruction format of a {@link MachineCode} in the table of a parameterized test: each row must have its fields. */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@ConvertWith(Format.Converter.class)
public @interface Format {

    InstructionFormat value();

    final class Converter extends AnnotationBasedArgumentConverter<Format> {

        @Override
        protected Object convert(Object source, Class<?> targetType, Format format) {
            return new MachineCode(format.value(), (String) source);
        }
    }
}