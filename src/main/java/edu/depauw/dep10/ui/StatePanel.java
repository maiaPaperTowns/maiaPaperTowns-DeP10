package edu.depauw.dep10.ui;

import java.awt.Font;

import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SpringLayout;
import javax.swing.border.BevelBorder;
import javax.swing.border.TitledBorder;

import edu.depauw.dep10.simulator2.Machine;
import edu.depauw.dep10.simulator2.State;
import edu.depauw.dep10.simulator2.dep10.Dep10Registers;
import edu.depauw.dep10.simulator2.dep10.ExtensibleTable;
import edu.depauw.dep10.simulator2.pep10.Pep10Registers;
import edu.depauw.dep10.util.Word;

public class StatePanel extends JPanel implements TabPanel {
    private static final long serialVersionUID = 661986232642713099L;
    
    static final int WORD_COLUMNS = 4;
    static final int BYTE_COLUMNS = 2;
    static final int BINARY_BYTE_COLUMNS = 8;

    private RegisterField regA;
    private RegisterField regX;
    private RegisterField regH;
    private RegisterField regNZVC;
    private RegisterField regPX;
    private RegisterField regIR1;
    private RegisterField regIR2;
    private RegisterField regEA;
    private RegisterField regPC;
    private RegisterField regSP;

    // Fancy machine registers; shown only while the fancy machine is on
    private RegisterField regMmu;
    private RegisterField regFault;
    private RegisterField regTimer;

    private JTextField txtOperation;

    private MemoryField memory;
    private StackField stack;

    private Pep10Registers state;
    private Machine machine;
    private Font font;
    
    /**
     * Create the panel.
     */
    public StatePanel() {
        this.state = null;
        this.machine = null;
        this.font = SourcePanel.DEFAULT_FONT;

        SpringLayout springLayout = new SpringLayout();
        setLayout(springLayout);

        regA = new RegisterField("A", WORD_COLUMNS);
        regA.setFont(font);
        springLayout.putConstraint(SpringLayout.NORTH, regA, 10, SpringLayout.NORTH, this);
        springLayout.putConstraint(SpringLayout.WEST, regA, 10, SpringLayout.WEST, this);
        add(regA);

        regX = new RegisterField("X", WORD_COLUMNS);
        regX.setFont(font);
        springLayout.putConstraint(SpringLayout.NORTH, regX, 0, SpringLayout.NORTH, regA);
        springLayout.putConstraint(SpringLayout.WEST, regX, 10, SpringLayout.EAST, regA);
        add(regX);

        regH = new RegisterField("H", WORD_COLUMNS);
        regH.setFont(font);
        springLayout.putConstraint(SpringLayout.NORTH, regH, 0, SpringLayout.NORTH, regA);
        springLayout.putConstraint(SpringLayout.WEST, regH, 10, SpringLayout.EAST, regX);
        add(regH);

        regNZVC = new RegisterField("P...NZVC", BINARY_BYTE_COLUMNS);
        regNZVC.setFont(font);
        springLayout.putConstraint(SpringLayout.NORTH, regNZVC, 0, SpringLayout.NORTH, regA);
        springLayout.putConstraint(SpringLayout.WEST, regNZVC, 10, SpringLayout.EAST, regH);
        add(regNZVC);

        regPX = new RegisterField("PX", BYTE_COLUMNS);
        regPX.setFont(font);
        springLayout.putConstraint(SpringLayout.NORTH, regPX, 10, SpringLayout.SOUTH, regA);
        springLayout.putConstraint(SpringLayout.WEST, regPX, 0, SpringLayout.WEST, regA);
        add(regPX);

        regIR1 = new RegisterField("IR1", BYTE_COLUMNS);
        regIR1.setFont(font);
        springLayout.putConstraint(SpringLayout.NORTH, regIR1, 0, SpringLayout.NORTH, regPX);
        springLayout.putConstraint(SpringLayout.WEST, regIR1, 0, SpringLayout.WEST, regX);
        add(regIR1);

        regIR2 = new RegisterField("IR2", WORD_COLUMNS);
        regIR2.setFont(font);
        springLayout.putConstraint(SpringLayout.NORTH, regIR2, 0, SpringLayout.NORTH, regPX);
        springLayout.putConstraint(SpringLayout.WEST, regIR2, 0, SpringLayout.WEST, regH);
        add(regIR2);

        regEA = new RegisterField("EA", WORD_COLUMNS);
        regEA.setFont(font);
        springLayout.putConstraint(SpringLayout.NORTH, regEA, 0, SpringLayout.NORTH, regPX);
        springLayout.putConstraint(SpringLayout.WEST, regEA, 0, SpringLayout.WEST, regNZVC);
        add(regEA);

        regPC = new RegisterField("PC", WORD_COLUMNS);
        regPC.setFont(font);
        springLayout.putConstraint(SpringLayout.NORTH, regPC, 10, SpringLayout.SOUTH, regPX);
        springLayout.putConstraint(SpringLayout.WEST, regPC, 0, SpringLayout.WEST, regPX);
        add(regPC);

        txtOperation = new JTextField();
        txtOperation.setColumns(10);
        txtOperation.setEditable(false);
        txtOperation.setFont(font);
        
        var borderOp = new JPanel();
        borderOp.setBorder(new TitledBorder(new BevelBorder(BevelBorder.LOWERED), "Next"));
        borderOp.add(txtOperation);
        springLayout.putConstraint(SpringLayout.NORTH, borderOp, 0, SpringLayout.NORTH, regPC);
        springLayout.putConstraint(SpringLayout.WEST, borderOp, 0, SpringLayout.WEST, regX);
        add(borderOp);

        regSP = new RegisterField("SP", WORD_COLUMNS);
        regSP.setFont(font);
        springLayout.putConstraint(SpringLayout.NORTH, regSP, 0, SpringLayout.NORTH, regPC);
        springLayout.putConstraint(SpringLayout.WEST, regSP, 0, SpringLayout.WEST, regNZVC);
        add(regSP);
        
        regTimer = new RegisterField("Timer", WORD_COLUMNS);
        regTimer.setFont(font);
        springLayout.putConstraint(SpringLayout.NORTH, regTimer, 0, SpringLayout.NORTH, regA);
        springLayout.putConstraint(SpringLayout.WEST, regTimer, 10, SpringLayout.EAST, regNZVC);
        regTimer.setToolTipText("Word at 0xFFF5: instructions left before the timer trap; 0 = off");
        add(regTimer);

        regMmu = new RegisterField("MMU", WORD_COLUMNS);
        regMmu.setFont(font);
        springLayout.putConstraint(SpringLayout.NORTH, regMmu, 0, SpringLayout.NORTH, regPX);
        springLayout.putConstraint(SpringLayout.WEST, regMmu, 0, SpringLayout.WEST, regTimer);
        regMmu.setToolTipText("Word at 0xFFF3: 0 = off, even = protection table, odd = translation table + 1");
        add(regMmu);

        regFault = new RegisterField("Fault", WORD_COLUMNS);
        regFault.setFont(font);
        springLayout.putConstraint(SpringLayout.NORTH, regFault, 0, SpringLayout.NORTH, regPC);
        springLayout.putConstraint(SpringLayout.WEST, regFault, 0, SpringLayout.WEST, regMmu);
        regFault.setToolTipText("Word at 0xFFF1: the address of the last memory fault");
        add(regFault);

        memory = new MemoryField();
        memory.setFont(font);
        springLayout.putConstraint(SpringLayout.NORTH, memory, 10, SpringLayout.SOUTH, regPC);
        springLayout.putConstraint(SpringLayout.WEST, memory, 0, SpringLayout.WEST, regPC);
        add(memory);

        stack = new StackField();
        stack.setFont(font);
        springLayout.putConstraint(SpringLayout.NORTH, stack, 10, SpringLayout.SOUTH, regSP);
        springLayout.putConstraint(SpringLayout.WEST, stack, 10, SpringLayout.EAST, memory);
        add(stack);
    }

    public void attach(State state, Machine machine) {
        this.state = (Pep10Registers) state;
        this.machine = machine;

        // The new machines have no MMU, timer or fault register (yet), and only the
        // fancy machine has H and the prefix
        regMmu.setVisible(false);
        regFault.setVisible(false);
        regTimer.setVisible(false);
        boolean fancy = state instanceof Dep10Registers;
        regH.setVisible(fancy);
        regPX.setVisible(fancy);

        memory.attach(state);
        stack.attach(state);
        refresh();
    }

    public void refresh() {
        if (state == null) {
            return;
        }

        regA.setText(state.getA().toString());
        regX.setText(state.getX().toString());
        regPC.setText(state.getPC().toString());
        regSP.setText(state.getSP().toString());
        regIR2.setText(state.getOperand().toString());
        regEA.setText(state.getEA().toString());

        if (state instanceof Dep10Registers fancy) {
            regH.setText(fancy.getH().toString());
            // IR1 is a word, with the prefix in the high byte
            var ir1 = fancy.get(Dep10Registers.IR1);
            regPX.setText(ir1.hi().toString());
            regIR1.setText(ir1.lo().toString());
        } else {
            regIR1.setText(state.getOpCode().toString());
        }

        txtOperation.setText(nextOperation());

        String flags = "0..." +
                (state.get(Pep10Registers.N) ? "1" : "0") +
                (state.get(Pep10Registers.Z) ? "1" : "0") +
                (state.get(Pep10Registers.V) ? "1" : "0") +
                (state.get(Pep10Registers.C) ? "1" : "0");
        regNZVC.setPlainText(flags);

        memory.refresh();
        stack.refresh();
    }

    /**
     * Decode the instruction at PC, without running it.
     */
    private String nextOperation() {
        var table = machine.getTable();
        var pc = state.getPC();
        int code = state.peekB(pc).value();
        var op = table.getOp(code);

        if (op instanceof ExtensibleTable.Prefix) {
            code = (code << 8) | state.peekB(pc.plus(1)).value();
            op = table.getOp(code);
        }

        return op == null ? "" : op.getMnemonic();
    }

    @Override
    public void setPanelFont(Font font) {
        regA.setFont(font);
        regX.setFont(font);
        regH.setFont(font);
        regNZVC.setFont(font);
        regPC.setFont(font);
        regSP.setFont(font);
        regMmu.setFont(font);
        regFault.setFont(font);
        regTimer.setFont(font);
        regPX.setFont(font);
        regIR1.setFont(font);
        regIR2.setFont(font);
        regEA.setFont(font);
        txtOperation.setFont(font);
        stack.setFont(font);
        memory.setFont(font);
    }

    @Override
    public String getTitle() {
        return "state";
    }
}
