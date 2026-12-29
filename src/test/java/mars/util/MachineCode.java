package mars.util;

import java.util.ArrayList;
import java.util.List;

/**
 * The 32 bits of an instruction, grouped by the fields of its format, e.g. "000010 00000100000000000000000001".
 * The groups are a part of the expected value: a boundary at the wrong place would name the wrong field in a failure.
 * In the table of a parameterized test {@link Format} names the format.
 */
public final class MachineCode {

    private final InstructionFormat format;
    private final String fields;
    private final int bits;

    public MachineCode(InstructionFormat format, String fields) {
        if (!format.matches(fields))
            throw new IllegalArgumentException("not the format " + format + ": " + fields);
        this.format = format;
        this.fields = fields;
        this.bits = Integer.parseUnsignedInt(fields.replace(" ", ""), 2);
    }

    int bits() {
        return bits;
    }

    /** the names of the fields in which the other bits are different */
    List<String> differentFields(int otherBits) {
        String[] groups = fields.split(" ");
        String[] otherGroups = groupLikeThis(otherBits).split(" ");
        List<String> different = new ArrayList<>();
        for (int i = 0; i < groups.length; i++)
            if (!groups[i].equals(otherGroups[i]))
                different.add(format.nameOfField(i));
        return different;
    }

    /** other bits in the same groups */
    String groupLikeThis(int otherBits) {
        StringBuilder grouped = new StringBuilder();
        int bit = 31;
        for (char c : fields.toCharArray()) {
            if (c == ' ') {
                grouped.append(' ');
            } else {
                grouped.append((otherBits >>> bit) & 1);
                bit--;
            }
        }
        return grouped.toString();
    }

    @Override
    public String toString() {
        return fields;
    }
}