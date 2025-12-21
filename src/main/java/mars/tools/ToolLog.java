package mars.tools;

import javax.swing.JTextArea;
import mars.Globals;

/**
 * Log text written by the simulator thread and shown in a text area by the event dispatch
 * thread.  Both keep only the most recent text, limited to Globals.maximumMessageCharacters.
 */
class ToolLog {

   private final StringBuilder unshown = new StringBuilder();

   synchronized void write(String text) {
      unshown.append(text);
      if (unshown.length() > 2L * Globals.maximumMessageCharacters) {
         unshown.delete(0, unshown.length() - Globals.maximumMessageCharacters);
      }
   }

   synchronized void clear() {
      unshown.setLength(0);
   }

   private synchronized String takeUnshown() {
      String text = unshown.toString();
      unshown.setLength(0);
      return text;
   }

   void showIn(JTextArea area) {
      String text = takeUnshown();
      if (text.isEmpty()) {
         return;
      }
      area.append(text);
      int excess = area.getDocument().getLength() - Globals.maximumMessageCharacters;
      if (excess > 0) {
         area.replaceRange("", 0, excess);
      }
      area.setCaretPosition(area.getDocument().getLength());
   }
}
