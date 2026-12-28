package mars.venus;

import java.awt.*;
import java.util.Map;
import javax.swing.JLabel;

/**
 * Column of line numbers shown beside the source code editor.  Draws only the numbers
 * that need painting, so its cost does not grow with the length of the file.
 */
class LineNumbers extends JLabel {

   private int lineCount = 0;

   /**
    * Set how many lines to number.
    * @param lineCount number of lines, 0 to display no numbers.
    */
   void setLineCount(int lineCount) {
      if (lineCount != this.lineCount) {
         this.lineCount = lineCount;
         revalidate();
         repaint();
      }
   }

   public Dimension getPreferredSize() {
      if (lineCount == 0) {
         return new Dimension();
      }
      FontMetrics metrics = getFontMetrics(getFont());
      int digits = Integer.toString(lineCount).length();
      return new Dimension(digits * metrics.charWidth('0') + 2 * metrics.charWidth(' '),
                           (lineCount + 1) * metrics.getHeight());
   }

   protected void paintComponent(Graphics g) {
      super.paintComponent(g);
      Graphics2D g2 = (Graphics2D) g.create();
      Map<?, ?> desktopHints = (Map<?, ?>) Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
      if (desktopHints != null) {
         g2.addRenderingHints(desktopHints);
      }
      g2.setFont(getFont());
      g2.setColor(getForeground());
      FontMetrics metrics = getFontMetrics(getFont());
      int height = metrics.getHeight();
      int digits = Integer.toString(lineCount).length();
      Rectangle clip = g2.getClipBounds();
      int last = Math.min(lineCount, (clip.y + clip.height - 1) / height + 1);
      for (int line = clip.y / height + 1; line <= last; line++) {
         String number = Integer.toString(line);
         g2.drawString(number, (digits - number.length()) * metrics.charWidth(' '),
                       (line - 1) * height + metrics.getAscent());
      }
      g2.dispose();
   }
}
