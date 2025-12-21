/*
Copyright (c) 2009,  Ingo Kofler, ITEC, Klagenfurt University, Austria

Developed by Ingo Kofler (ingo.kofler@itec.uni-klu.ac.at)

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

package mars.tools;

import java.awt.Color;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Observable;

import javax.swing.JComponent;
import javax.swing.JTable;

import mars.ProgramStatement;
import mars.mips.hardware.AccessNotice;
import mars.mips.hardware.AddressErrorException;
import mars.mips.hardware.Memory;
import mars.mips.hardware.MemoryAccessNotice;
import mars.mips.hardware.RegisterFile;
//import mars.tools.bhtsim.BHTSimGUI;
//import mars.tools.bhtsim.BHTableModel;


/**
 * A MARS tool for simulating branch prediction with a Branch History Table (BHT)
 * <p>
 * The simulation is based on observing the access to the instruction memory area (text segment). 
 * If a branch instruction is encountered, a prediction based on a BHT is performed. 
 * The outcome of the branch is compared with the prediction and the prediction is updated accordingly.
 * Statistics about the correct and incorrect number of predictions can be obtained for each BHT entry.  
 * The number of entries in the BHT and the history that is considered for each prediction can be configured interactively.
 * A change of the configuration however causes a re-initialization of the BHT.
 * <p>
 * The tool can be used to show how branch prediction works in case of loops and how effective such simple methods are. 
 * In case of nested loops the difference of BHT with 1 or 2 Bit history can be explored and visualized.
 * 
 * @author ingo.kofler@itec.uni-klu.ac.at
 */
//@SuppressWarnings("serial")
public class BHTSimulator extends AbstractMarsToolAndApplication implements ActionListener {
	
	
	/** constant for the default size of the BHT */
	public static final int BHT_DEFAULT_SIZE = 16;
	
	/** constant for the default history size */
	public static final int BHT_DEFAULT_HISTORY = 1;

	/** constant for the default inital value */
	public static final boolean BHT_DEFAULT_INITVAL = false;
	
	/** the name of the tool */
	public static final String BHT_NAME = "BHT Simulator";

	/** the version of the tool */	
	public static final String BHT_VERSION = "Version 1.0 (Ingo Kofler)";
	
	/** the heading of the tool */
	public static final String BHT_HEADING = "Branch History Table Simulator";
		
	/** the GUI of the BHT simulator */
	private BHTSimGUI m_gui; 	
	
	/** the model of the BHT */
	private BHTableModel m_bhtModel;
			
	/** state variable that indicates that the last instruction was a branch instruction (if address != 0) or not (address == 0) */
	private int m_pendingBranchInstAddress;
	
	/** state variable that signals if the last branch was taken */
	private boolean m_lastBranchTaken;
	
	/** guards the BHT and the fields below, written by the simulator thread and shown by the event dispatch thread */
	private final Object m_lock = new Object();
	
	/** texts describing the branch instruction being executed */
	private String m_instruction = "", m_address = "", m_index = "";
	
	/** range of marked BHT rows, empty if the last row precedes the first */
	private int m_firstMarkedRow = 0, m_lastMarkedRow = -1;
	
	/** color of the marked BHT rows, null before the first branch */
	private Color m_markColor;
	
	private final ToolLog m_log = new ToolLog();
	
	
	/**
	 * Creates a BHT Simulator with given name and heading.
	 */
	public BHTSimulator() {
		super(BHTSimulator.BHT_NAME+", "+BHTSimulator.BHT_VERSION, BHTSimulator.BHT_HEADING);
	}
	
	
	/**
	 *  Adds BHTSimulator as observer of the text segment.
	 */
	protected void addAsObserver() { 
		addAsObserver(Memory.textBaseAddress, Memory.textLimitAddress);
		addAsObserver(RegisterFile.getProgramCounterRegister());
	}
	
	
	/**
	 *  Removes BHTSimulator as observer of the text segment and the program counter.
	 */
	protected void deleteAsObserver() { 
		super.deleteAsObserver();
		deleteAsObserver(RegisterFile.getProgramCounterRegister());
	}
	
	
	/**
	 * Creates a GUI and initialize the GUI with the default values.
	 */
	protected JComponent buildMainDisplayArea() {

		m_gui = new BHTSimGUI();				
		m_bhtModel = new BHTableModel(BHTSimulator.BHT_DEFAULT_SIZE, BHTSimulator.BHT_DEFAULT_HISTORY, BHT_DEFAULT_INITVAL);		
		
		m_gui.getTabBHT().setModel(m_bhtModel);														
		m_gui.getCbBHThistory().setSelectedItem(BHTSimulator.BHT_DEFAULT_HISTORY);
		m_gui.getCbBHTentries().setSelectedItem(BHTSimulator.BHT_DEFAULT_SIZE);
		
		m_gui.getCbBHTentries().addActionListener(this);
		m_gui.getCbBHThistory().addActionListener(this);		
		m_gui.getCbBHTinitVal().addActionListener(this);
		
		return m_gui;
	}

	
	/**
	 * Returns the name of the tool.
	 * @return the tool's name as String
	 */
	public String getName() {
		return BHTSimulator.BHT_NAME;
	}


	/**
	 * Performs a reset of the simulator.
	 * This causes the BHT to be reseted and the log messages to be cleared.
	 */
	protected void reset() {			
		resetSimulator();
	}
	
	
	/**
	 * Handles the actions when selecting another value in one of the two combo boxes.
	 * Selecting a different BHT size or history causes a reset of the simulator.
	 */
	public void actionPerformed(ActionEvent event) {
		// change of the BHT size or BHT bit configuration
		// resets the simulator
		if (event.getSource() == m_gui.getCbBHTentries() || event.getSource() == m_gui.getCbBHThistory() || event.getSource() == m_gui.getCbBHTinitVal()) {			
			resetSimulator();
		}		
	}
	
	
	/**
	 * Resets the simulator by clearing the GUI elements and resetting the BHT.  
	 */
	protected void resetSimulator() {
		synchronized (m_lock) {
			clearCurrentBranch();
			m_log.clear();
			m_bhtModel.initBHT(((Integer)m_gui.getCbBHTentries().getSelectedItem()).intValue(), 
					((Integer)m_gui.getCbBHThistory().getSelectedItem()).intValue(), 
					((String)m_gui.getCbBHTinitVal().getSelectedItem()).equals(BHTSimGUI.BHT_TAKE_BRANCH));		
		
			m_pendingBranchInstAddress = 0;
			m_lastBranchTaken = false;
		}
		m_gui.getTaLog().setText("");
		updateDisplay();
	}
	
	
	private void clearCurrentBranch() {
		m_instruction = m_address = m_index = "";
		m_firstMarkedRow = 0;
		m_lastMarkedRow = -1;
	}
	
	
	/**
	 * Shows the current branch instruction, the BHT and the new log messages.
	 */
	protected void updateDisplay() {
		String instruction, address, index;
		int firstMarkedRow, lastMarkedRow;
		Color markColor;
		synchronized (m_lock) {
			instruction = m_instruction;
			address = m_address;
			index = m_index;
			firstMarkedRow = m_firstMarkedRow;
			lastMarkedRow = m_lastMarkedRow;
			markColor = m_markColor;
		}
		m_gui.getTfInstruction().setText(instruction);
		m_gui.getTfAddress().setText(address);
		m_gui.getTfIndex().setText(index);
		
		JTable table = m_gui.getTabBHT();
		m_bhtModel.fireTableRowsUpdated(0, m_bhtModel.getRowCount()-1);
		if (markColor != null) {
			table.setSelectionBackground(markColor);
		}
		if (firstMarkedRow <= lastMarkedRow) {
			table.setRowSelectionInterval(firstMarkedRow, lastMarkedRow);
		}
		else {
			table.clearSelection();
		}
		m_log.showIn(m_gui.getTaLog());
	}
	
	
	/**
	 * Handles the execution branch instruction.
	 * This method is called each time a branch instruction is executed.
	 * Based on the address of the instruction the corresponding index into the BHT is calculated.
	 * The prediction is obtained from the BHT at the calculated index and is visualized appropriately. 
	 *  
	 * @param stmt the branch statement that is executed 
	 */
	protected void handlePreBranchInst(ProgramStatement stmt) {
		
		String strStmt = stmt.getBasicAssemblyStatement();
		int address = stmt.getAddress();
		int idx = m_bhtModel.getIdxForAddress(address);		
		
		m_instruction = strStmt;
		m_address = "0x" + Integer.toHexString(address);
		m_index = "" + idx;
						
		// mark the affected BHT row, along with adjacent rows still marked by the previous branch
		m_markColor = BHTSimGUI.COLOR_PREPREDICTION;
		if (m_firstMarkedRow > m_lastMarkedRow || idx < m_firstMarkedRow-1 || idx > m_lastMarkedRow+1) {
			m_firstMarkedRow = m_lastMarkedRow = idx;
		}
		else {
			m_firstMarkedRow = Math.min(m_firstMarkedRow, idx);
			m_lastMarkedRow = Math.max(m_lastMarkedRow, idx);
		}
		
		// add output to log
		m_log.write("instruction " + strStmt + " at address 0x" + Integer.toHexString(address) + ", maps to index " + idx + "\n");
		m_log.write("branches to address 0x" + BHTSimulator.extractBranchAddress(stmt) + "\n");		
		m_log.write("prediction is: " + (m_bhtModel.getPredictionAtIdx(idx) ? "take" : "do not take") + "...\n");
				
	}
			
	
	/**
	 * Handles the execution of the branch instruction. 
	 * The correctness of the prediction is visualized in both the table and the log message area.
	 * The BHT is updated based on the information if the branch instruction was taken or not.  
	 * 
	 * @param branchInstAddr the address of the branch instruction 
	 * @param branchTaken the information if the branch is taken or not (determined in a step before)
	 */
	protected void handleExecBranchInst(int branchInstAddr, boolean branchTaken) {
										
		// determine the index in the BHT for the branch instruction
		int idx = m_bhtModel.getIdxForAddress(branchInstAddr);
		
		// check if the prediction is correct 
		boolean correctPrediction = m_bhtModel.getPredictionAtIdx(idx) == branchTaken;
		
		m_markColor = correctPrediction ? BHTSimGUI.COLOR_PREDICTION_CORRECT: BHTSimGUI.COLOR_PREDICTION_INCORRECT;
				
		// add some output at the log
		m_log.write("branch " + (branchTaken ? "taken" : "not taken") + ", prediction was " + ( correctPrediction ? "correct" : "incorrect") + "\n\n");		
		
		m_bhtModel.updatePredictionAtIdx(idx, branchTaken);				
	}
	
	
	/**
	 * Determines if the instruction is a branch instruction or not.
	 * 
	 * @param stmt the statement to investigate
	 * @return true, if stmt is a branch instruction, otherwise false
	 */
	protected static boolean isBranchInstruction(ProgramStatement stmt) {
		
		int opCode = stmt.getBinaryStatement() >>> (32-6);
		int funct = stmt.getBinaryStatement() & 0x1F;
				
		if (opCode == 0x01) {
			if (0x00 <= funct && funct <= 0x07) return true; //  bltz, bgez, bltzl, bgezl
			if (0x10 <= funct && funct <= 0x13) return true; // bltzal, bgezal, bltzall, bgczall			
		}

		if (0x04 <= opCode && opCode <= 0x07) return true; // beq, bne, blez, bgtz
		if (0x14 <= opCode && opCode <= 0x17) return true; // beql, bnel, blezl, bgtzl
		
		return false;
	}
	
	
	/**
	 * Checks if the branch instruction delivered as parameter will branch or not.
	 * 
	 * @param stmt the branch instruction to be investigated
	 * @return true if the branch will be taken, otherwise false
	 */	
	protected static boolean willBranch(ProgramStatement stmt) {
		int opCode = stmt.getBinaryStatement() >>> (32-6);
		int funct = stmt.getBinaryStatement() & 0x1F;
		int rs = stmt.getBinaryStatement() >>> (32-6-5) & 0x1F;
		int rt = stmt.getBinaryStatement() >>> (32-6-5-5) & 0x1F;
		
		int valRS = RegisterFile.getRegisters()[rs].getValue();
		int valRT = RegisterFile.getRegisters()[rt].getValue();
					
		
		if (opCode == 0x01) {
			switch (funct) {			
			case 0x00: return valRS < 0; // bltz
			case 0x01: return valRS >= 0; // bgez
			case 0x02: return valRS < 0; // bltzl
			case 0x03: return valRS >= 0; // bgezl			
			}
		}

		switch (opCode) {
		case 0x04: return valRS == valRT;
		case 0x05: return valRS != valRT;
		case 0x06: return valRS <= 0;
		case 0x07: return valRS >= 0;
		case 0x14: return valRS == valRT;
		case 0x15: return valRS != valRT;
		case 0x16: return valRS <= 0;
		case 0x17: return valRS >= 0;
		}
		
		return true;
	}
	
	
	/**
	 * Extracts the target address of the branch.
	 * 
	 * In MIPS the target address is encoded as 16-bit value. 
	 * The target address is encoded relative to the address of the instruction after the branch instruction
	 * 
	 * @param stmt the branch instruction
	 * @return the address of the instruction that is executed if the branch is taken
	 */
	protected static int extractBranchAddress(ProgramStatement stmt) {
		short offset = (short)(stmt.getBinaryStatement() & 0xFFFF); 						
		return stmt.getAddress() + (offset<<2) + 4;				
	}
	
	
	/**
	 * Callback for text segment access by the MIPS simulator.
	 * 
	 * The method is called each time the text segment is accessed to fetch the next instruction.
	 * If the next instruction to execute was a branch instruction, the branch prediction is performed and visualized.
	 * In case the last instruction was a branch instruction, the outcome of the branch prediction is analyzed and visualized.
	 *
	 * @param resource the observed resource
	 * @param notice signals the type of access (memory, register etc.)
	 */
	protected void processMIPSUpdate(Observable resource, AccessNotice notice) {
				
		if (!notice.accessIsFromMIPS()) return;
			
		
		if (notice.getAccessType() == AccessNotice.READ && notice instanceof MemoryAccessNotice) {			
			
			// now it is safe to make a cast of the notice
			MemoryAccessNotice memAccNotice = (MemoryAccessNotice) notice;
			
			try {				
				// access the statement in the text segment without notifying other tools etc.
				ProgramStatement stmt = Memory.getInstance().getStatementNoNotify(memAccNotice.getAddress());
				
				// necessary to handle possible null pointers at the end of the program 
				// (e.g., if the simulator tries to execute the next instruction after the last instruction in the text segment) 
				synchronized (m_lock) {
					if (stmt != null) {								
						
						boolean clearCurrentBranch = true;
						
						// first, check if there's a pending branch to handle
						if (m_pendingBranchInstAddress != 0) {						
							handleExecBranchInst(m_pendingBranchInstAddress, m_lastBranchTaken);
							clearCurrentBranch = false;
							m_pendingBranchInstAddress = 0;
						}
						
						
						// if current instruction is branch instruction
						if (BHTSimulator.isBranchInstruction(stmt)) {						
							handlePreBranchInst(stmt);
							m_lastBranchTaken = willBranch(stmt);
							m_pendingBranchInstAddress = stmt.getAddress();
							clearCurrentBranch = false;
						}
	
						
						if (clearCurrentBranch) {
							clearCurrentBranch();						
						}
					}					
					else {
						// check if there's a pending branch to handle
						if (m_pendingBranchInstAddress != 0) {						
							handleExecBranchInst(m_pendingBranchInstAddress, m_lastBranchTaken);						
							m_pendingBranchInstAddress = 0;
						}
					}
				}
			} 
			catch (AddressErrorException e) {			
				// silently ignore these exceptions
			}			
					
		}
	}
}
