   package mars.mips.dump;

   import mars.Globals;
   import mars.mips.hardware.*;
   import mars.util.Binary;
   import java.io.*;

/**
 * Intel's Hex memory initialization format
 * @author Leo Alterman
 * @version July 2011
 */

    public class IntelHexDumpFormat extends AbstractDumpFormat {
   
   /**
   * Constructor.  File extention is "hex".
   */   
       public IntelHexDumpFormat() {
         super("Intel hex format", "HEX", "Written as Intel Hex Memory File", "hex");
      }
   
   /**
   *  Write MIPS memory contents according to the Memory Initialization File
   *  (MIF) specification. 
   *
   *  @param  file  File in which to store MIPS memory contents.  
   *  @param firstAddress first (lowest) memory address to dump.  In bytes but
   *  must be on word boundary.
   *  @param lastAddress last (highest) memory address to dump.  In bytes but
   *  must be on word boundary.  Will dump the word that starts at this address.
   *  @throws AddressErrorException if firstAddress is invalid or not on a word boundary.
   *  @throws IOException if error occurs during file output.
   */
       public void dumpMemoryRange(File file, int firstAddress, int lastAddress)
          throws AddressErrorException, IOException {
            PrintStream out = new PrintStream(new BufferedOutputStream(new FileOutputStream(file)));
            StringBuilder line = new StringBuilder(24);
            try {
               for (int address = firstAddress; address <= lastAddress; address += Memory.WORD_LENGTH_BYTES) {
                  Integer temp = Globals.memory.getRawWordOrNull(address);
                  if (temp == null) 
                     break;
                  int word = temp.intValue();
                  int offset = address - firstAddress;
                  if (offset != 0 && (offset & 0xFFFF) == 0) {
                     // Data records hold 16-bit addresses.  Extended linear address record gives upper half.
                     int upper = offset >>> 16;
                     int upperChksum = 0xFF & -(2 + 4 + (upper >> 8) + (0xFF & upper));
                     out.println(String.format(":02000004%04X%02X", upper, upperChksum));
                  }
                  String string = Binary.intToHexString(word).substring(2);
                  String addr = Binary.intToHalfHexString(offset).substring(2);
                  int tmp_chksum = 4;
                  tmp_chksum += 0xFF & offset;
                  tmp_chksum += 0xFF & (offset >> 8);
                  tmp_chksum += 0xFF & word;
                  tmp_chksum += 0xFF & (word >> 8);
                  tmp_chksum += 0xFF & (word >> 16);
                  tmp_chksum += 0xFF & (word >> 24);
                  tmp_chksum = (~(tmp_chksum & 0xFF) + 1) & 0xFF;
                  line.setLength(0);
                  line.append(":04").append(addr).append("00").append(string);
                  if (tmp_chksum < 0x10) {
                     line.append('0');
                  }
                  line.append(Integer.toHexString(tmp_chksum));
                  out.println(line.toString().toUpperCase());
               }
               out.println(":00000001FF");
            } 
            finally { 
               out.close(); 
            }
            
      }
   }
