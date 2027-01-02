package mars.util;

import java.util.ArrayList;
import java.util.List;

/**
 * The instruction formats of MIPS32: name and width of their fields.
 * MIPS32 has names only for J, I and R. The others have the same or other fields and are named after their instructions.
 */
public enum InstructionFormat {
    J("opcode:6 instr_index:26"),

    I("opcode:6 rs:5 rt:5 immediate:16"),
    LOAD_STORE("opcode:6 base:5 rt:5 offset:16"),
    FLOATING_POINT_LOAD_STORE("opcode:6 base:5 ft:5 offset:16"),
    BRANCH("opcode:6 rs:5 rt/operation:5 offset:16"),
    TRAP_IMMEDIATE("opcode:6 rs:5 operation:5 immediate:16"),

    R("opcode:6 rs:5 rt:5 rd:5 sa:5 function:6"),
    FLOATING_POINT("opcode:6 fmt:5 ft:5 fs:5 fd:5 function:6"),

    TRAP("opcode:6 rs:5 rt:5 code:10 function:6"),
    BREAK("opcode:6 code:20 function:6"),
    ERET("opcode:6 CO:1 0:19 function:6"),
    FLOATING_POINT_BRANCH("opcode:6 BC:5 cc:3 nd:1 tf:1 offset:16"),
    CONDITIONAL_MOVE("opcode:6 rs/fmt:5 cc:3 0:1 tf:1 rd/fs:5 0/fd:5 function:6"),
    COMPARE("opcode:6 fmt:5 ft:5 fs:5 cc:3 0:2 FC:2 cond:4"),
    COPROCESSOR_0_MOVE("opcode:6 operation:5 rt:5 rd:5 0:8 sel:3"),
    COPROCESSOR_1_MOVE("opcode:6 operation:5 rt:5 fs:5 0:11");

    private final String description;
    private final List<String> names = new ArrayList<>();
    private final List<Integer> widths = new ArrayList<>();

    InstructionFormat(String description) {
        this.description = description;
        for (String field : description.split(" ")) {
            String[] nameAndWidth = field.split(":");
            names.add(nameAndWidth[0]);
            widths.add(Integer.valueOf(nameAndWidth[1]));
        }
        if (widths.stream().mapToInt(Integer::intValue).sum() != 32)
            throw new IllegalArgumentException("not 32 bits: " + description);
    }

    boolean matches(String fields) {
        List<Integer> actual = new ArrayList<>();
        for (String field : fields.split(" "))
            actual.add(field.length());
        return widths.equals(actual);
    }

    String nameOfField(int index) {
        return names.get(index);
    }

    /** e.g. "I (opcode:6 rs:5 rt:5 immediate:16)" */
    @Override
    public String toString() {
        return name() + " (" + description + ")";
    }
}