package mars.assembler;

import java.util.*;

import mars.ErrorList;
import mars.ErrorMessage;
import mars.MIPSprogram;
import mars.mips.hardware.RegisterFile;
import mars.mips.hardware.Coprocessor0;
import mars.mips.hardware.Coprocessor1;

/*
Copyright (c) 2013-2014.

Permission is hereby granted, free of charge, to any person obtaining 
a copy of this software and associated documentation files (the 
"Software"), to deal in the Software without restriction, including 
without limitation the rights to use, copy, modify, merge, publish, 
distribute, sublicense, and/or sell copies of the Software, and to 
permit persons to whom the Software is furnished to do so, subject 
to the following conditions:

The above copyright notice and this permission notice shall be 
included in all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, 
EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF 
MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. 
IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR 
ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF 
CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION 
WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.

(MIT license, http://www.opensource.org/licenses/mit-license.html)
 */

/**
 * Stores information of a macro definition.
 * 
 * @author M.H.Sekhavat {@literal <sekhavat17@gmail.com>}
 */
public class Macro {
   private String name;
   private MIPSprogram program;
   private List<String> labels;

/**
 * first and last line number of macro definition. first line starts with
 * .macro directive and last line is .end_macro directive.
 */
   private int fromLine, toLine;
   private int origFromLine, origToLine;
/**
 * arguments like <code>%arg</code> will be substituted by macro expansion
 */
   private List<String> args;

   public Macro() {
      name = "";
      program = null;
      fromLine = toLine = 0;
      origFromLine = origToLine = 0;
      args = new ArrayList<>();
      labels = new ArrayList<>();
   }

   public String getName() {
      return name;
   }

   public void setName(String name) {
      this.name = name;
   }

   public MIPSprogram getProgram() {
      return program;
   }

   public void setProgram(MIPSprogram program) {
      this.program = program;
   }

   public int getFromLine() {
      return fromLine;
   }
	
   public int getOriginalFromLine() {
      return this.origFromLine;
   }
	
   public void setFromLine(int fromLine) {
      this.fromLine = fromLine;
   }

   public void setOriginalFromLine(int origFromLine) {
      this.origFromLine = origFromLine;
   }

   public int getToLine() {
      return toLine;
   }
	
   public int getOriginalToLine() {
      return this.origToLine;
   }
	
   public void setToLine(int toLine) {
      this.toLine = toLine;
   }

   public void setOriginalToLine(int origToLine) {
      this.origToLine = origToLine;
   }
	
   public List<String> getArgs() {
      return args;
   }

   public void setArgs(ArrayList<String> args) {
      this.args = args;
   }

/**
 * @param obj
 *            {@link Macro} object to check if their name and count of
 *            arguments are same
 */
   @Override
    public boolean equals(Object obj) {
      if (obj instanceof Macro) {
         Macro macro = (Macro) obj;
         return macro.getName().equals(name) && (macro.args.size() == args.size());
      }
      return super.equals(obj);
   }

   public void addArg(String value) {
      args.add(value);
   }

/**
 * Substitutes macro arguments in a line of source code inside macro
 * definition to be parsed after macro expansion. <br>
 * Also appends "_M#" to all labels defined inside macro body where # is value of <code>counter</code>
 * 
 * @param line
 *            source line number in macro definition to be substituted
 * @param args
 * @param counter
 *            unique macro expansion id
 * @param errors
 * @return <code>line</code>-th line of source code, with substituted
 *         arguments
 */

   public String getSubstitutedLine(int line, TokenList args, long counter, ErrorList errors) {
      TokenList tokens = program.getTokenList().get(line - 1);
      String s = program.getSourceLine(line);
      HashMap<String, String> substitutions = new HashMap<>();

      for (int i = 0; i < tokens.size(); i++) {
         Token token = tokens.get(i);
         String value = token.getValue();
         if (tokenIsMacroParameter(value, true)) {
            int repl = -1;
            for (int j = 0; j < this.args.size(); j++) {
               if (this.args.get(j).equals(value)) {
                  repl = j;
                  break;
               }
            }
            if (repl != -1) {
               substitutions.put(value, args.get(repl + 1).toString());
            } else {
               errors.add(new ErrorMessage(program, token.getSourceLine(),
                  token.getStartPos(), "Unknown macro parameter"));
            }
         }
         else if (tokenIsMacroLabel(value)) {
            substitutions.put(value, value + "_M" + counter);
         }
      }
      if (substitutions.isEmpty()) {
         return s;
      }
      return replaceTokens(s, substitutions);
   }


/**
 * returns true if <code>value</code> is name of a label defined in this macro's body.
 * @param value
 * @return
 */
   private boolean tokenIsMacroLabel(String value) {
      return (Collections.binarySearch(labels, value)>=0);
   }

   private String replaceTokens(String source, Map<String, String> substitutions) {
      StringBuilder result = new StringBuilder(source.length());
      int len = source.length();
      int i = 0;
      while (i < len) {
         char c = source.charAt(i);
         if (c == '#') {
            result.append(source, i, len);
            break;
         }
         if (c == '"' || c == '\'') {
            int start = i++;
            boolean escaped = false;
            while (i < len) {
               char ch = source.charAt(i++);
               if (escaped) {
                  escaped = false;
               } else if (ch == '\\') {
                  escaped = true;
               } else if (ch == c) {
                  break;
               }
            }
            result.append(source, start, i);
            continue;
         }
         if (isTokenDelimiter(c)) {
            result.append(c);
            i++;
            continue;
         }
         int start = i;
         while (i < len && !isTokenDelimiter(source.charAt(i))) {
            i++;
         }
         String word = source.substring(start, i);
         String substitute = substitutions.get(word);
         result.append(substitute != null ? substitute : word);
      }
      return result.toString();
   }

   private static boolean isTokenDelimiter(char c) {
      return c == ' ' || c == '\t' || c == ',' || c == ':' || c == '(' || c == ')'
          || c == '+' || c == '-' || c == '#' || c == '"' || c == '\'' || c == '\r' || c == '\n';
   }
	
/**
 * returns whether <code>tokenValue</code> is macro parameter or not
 * @param tokenValue
 * @param acceptSpimStyleParameters accepts SPIM-style parameters which begin with '$' if true
 * @return
 */
   public static boolean tokenIsMacroParameter(String tokenValue, boolean acceptSpimStyleParameters) {
      if (acceptSpimStyleParameters) {
         // Bug fix: SPIM accepts parameter names that start with $ instead of %.  This can
			// lead to problems since register names also start with $.  This IF condition
			// should filter out register names.  Originally filtered those from regular set but not
         // from Coprocessor0 or Coprocessor1 register sets.  Expanded the condition. 
			// DPS  7-July-2014.
         if (tokenValue.length() > 0 && tokenValue.charAt(0) == '$' &&
            RegisterFile.getUserRegister(tokenValue) == null &&
            Coprocessor0.getRegister(tokenValue) == null &&  // added 7-July-2014
            Coprocessor1.getRegister(tokenValue) == null)    // added 7-July-2014
         {
            return true;
         }
      }
      return tokenValue.length() > 1 && tokenValue.charAt(0) == '%';
   }

   public void addLabel(String value) {
      labels.add(value);
   }

/**
 * Operations to be done on this macro before it is committed in macro pool.
 */
   public void readyForCommit() {
      Collections.sort(labels);
   }



}
