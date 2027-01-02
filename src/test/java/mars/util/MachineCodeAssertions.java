package mars.util;

import static org.junit.jupiter.api.AssertionFailureBuilder.assertionFailure;

public final class MachineCodeAssertions {

    /** A failure names the different fields and shows the bits in the fields: in a plain number nobody sees what is wrong. */
    public static void assertMachineCode(MachineCode expected, int actual) {
        if (expected.bits() != actual)
            assertionFailure().message(String.join(", ", expected.differentFields(actual)))
                    .expected(expected).actual(expected.groupLikeThis(actual)).buildAndThrow();
    }
}