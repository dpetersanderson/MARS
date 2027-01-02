package mars.util;

import mars.ErrorMessage;
import mars.ProcessingException;
import org.junit.jupiter.api.function.Executable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Assertions for the errors MARS reports. */
public final class ErrorAssertions {

    private ErrorAssertions() {
    }

    /**
     * MARS has to report exactly one error, in the given line of the program.
     * The text of the message is not compared, as it may be reworded without a change of behaviour.
     */
    public static void assertErrorInLine(int expectedLine, Executable executable) {
        ProcessingException exception = assertThrows(ProcessingException.class, executable);
        List<Integer> lines = new ArrayList<>();
        for (ErrorMessage message : exception.errors().getErrorMessages()) {
            if (!message.isWarning()) {
                lines.add(message.getLine());
            }
        }
        assertEquals(Collections.singletonList(expectedLine), lines, "lines with an error");
    }
}