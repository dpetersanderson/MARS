package mars.util;

import mars.ErrorList;
import mars.ErrorMessage;
import mars.MIPSprogram;
import mars.ProcessingException;
import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;

import static mars.util.ErrorAssertions.assertErrorInLine;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ErrorAssertionsTest {

    private static final MIPSprogram PROGRAM = new MIPSprogram();

    private final ErrorList errors = new ErrorList();

    private void throwErrors() throws ProcessingException {
        throw new ProcessingException(errors);
    }

    @Test
    void errorInTheExpectedLine() {
        errors.add(new ErrorMessage(PROGRAM, 2, 1, "error"));
        assertErrorInLine(2, this::throwErrors);
    }

    @Test
    void errorInAnotherLine() {
        errors.add(new ErrorMessage(PROGRAM, 3, 1, "error"));
        AssertionFailedError failure = assertThrows(AssertionFailedError.class, () -> assertErrorInLine(2, this::throwErrors));
        assertEquals("lines with an error ==> expected: <[2]> but was: <[3]>", failure.getMessage());
    }

    @Test
    void noErrorMessage() {
        AssertionFailedError failure = assertThrows(AssertionFailedError.class, () -> assertErrorInLine(2, this::throwErrors));
        assertEquals("lines with an error ==> expected: <[2]> but was: <[]>", failure.getMessage());
    }

    @Test
    void secondError() {
        errors.add(new ErrorMessage(PROGRAM, 2, 1, "error"));
        errors.add(new ErrorMessage(PROGRAM, 3, 1, "error"));
        AssertionFailedError failure = assertThrows(AssertionFailedError.class, () -> assertErrorInLine(2, this::throwErrors));
        assertEquals("lines with an error ==> expected: <[2]> but was: <[2, 3]>", failure.getMessage());
    }

    @Test
    void warningIsNotAnError() {
        errors.add(new ErrorMessage(ErrorMessage.WARNING, PROGRAM, 1, 1, "warning"));
        errors.add(new ErrorMessage(PROGRAM, 2, 1, "error"));
        assertErrorInLine(2, this::throwErrors);
    }

    @Test
    void noException() {
        AssertionFailedError failure = assertThrows(AssertionFailedError.class, () -> assertErrorInLine(2, () -> { }));
        assertEquals("Expected mars.ProcessingException to be thrown, but nothing was thrown.", failure.getMessage());
    }
}