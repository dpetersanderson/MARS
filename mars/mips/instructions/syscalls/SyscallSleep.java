   package mars.mips.instructions.syscalls;
   import mars.util.*;
   import mars.mips.hardware.*;
	import mars.simulator.*;
   import mars.*;

/*
Copyright (c) 2003-2008,  Pete Sanderson and Kenneth Vollmar

Developed by Pete Sanderson (psanderson@otterbein.edu)
and Kenneth Vollmar (kenvollmar@missouristate.edu)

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
 * Service to cause the MARS Java thread to sleep for (at least) the specified number of milliseconds.
 * This timing will not be precise as the Java implementation will add some overhead.
 *
 */

    public class SyscallSleep extends AbstractSyscall {
       private static final int SHORT_SLEEP = 50;
   
   /**
    * Build an instance of the syscall with its default service number and name.
    */
       public SyscallSleep() {
         super(32, "Sleep");
      }

   /**
   * System call to cause the MARS Java thread to sleep for (at least) the specified number of milliseconds.
   * This timing will not be precise as the Java implementation will add some overhead.
   */
       public void simulate(ProgramStatement statement) throws ProcessingException {
          // Input arguments: $a0 is the length of time to sleep in milliseconds.

               try
               {
                  // units of milliseconds  1000 millisec = 1 sec.
                  long remaining = RegisterFile.getValue(4);
                  long end = System.nanoTime()/1000000 + remaining;
                  // The simulator holds the lock during an instruction.  Waiting gives it up, so that a long
                  // sleep does not block the GUI.  Timed waits are imprecise, so sleep for the last part.
                  synchronized (Globals.memoryAndRegistersLock)
                  {
                     while (remaining > SHORT_SLEEP)
                     {
                        Globals.memoryAndRegistersLock.wait(remaining - SHORT_SLEEP);
                        remaining = Math.max(0, end - System.nanoTime()/1000000);
                     }
                  }
                  Thread.sleep(remaining);
               }
               catch (InterruptedException e)
               {
                   return; // no exception handling
               }
               catch (IllegalArgumentException e)
               {
                   throw new ProcessingException(statement,
                           "sleep time cannot be negative (syscall "+this.getNumber()+")",
                           Exceptions.SYSCALL_EXCEPTION);
               }
       }

   }
