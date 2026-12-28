package mars.venus;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.SwingUtilities;

/**
 * Hands display updates over to the event dispatch thread.  Observers of MIPS memory and
 * registers are notified on the simulator thread while it holds Globals.memoryAndRegistersLock,
 * so they can neither touch Swing components nor wait for the event dispatch thread.
 */
public final class DisplayUpdater {

   private static final Map<Object, Runnable> pending = new LinkedHashMap<>();

   private DisplayUpdater() {
   }

   /**
    * Runs an update at once if called on the event dispatch thread, otherwise queues it without
    * waiting.  An update replaces the one still queued under the same key.  Queued updates run
    * in the order of their latest request.
    * @param key identifies what is being updated
    * @param update the display update
    */
   public static void update(Object key, Runnable update) {
      if (SwingUtilities.isEventDispatchThread()) {
         synchronized (pending) {
            pending.remove(key);
         }
         update.run();
         return;
      }
      boolean replaced;
      synchronized (pending) {
         replaced = pending.remove(key) != null;
         pending.put(key, update);
      }
      if (!replaced) {
         SwingUtilities.invokeLater(DisplayUpdater::runNext);
      }
   }

   private static void runNext() {
      Runnable update = null;
      synchronized (pending) {
         Iterator<Runnable> updates = pending.values().iterator();
         if (updates.hasNext()) {
            update = updates.next();
            updates.remove();
         }
      }
      if (update != null) {
         update.run();
      }
   }
}
