package edu.depauw.dep10.simulator2.dep10;

import java.io.InputStream;
import java.io.PrintStream;

import edu.depauw.dep10.simulator2.Fault;
import edu.depauw.dep10.simulator2.Image;
import edu.depauw.dep10.simulator2.Machine;
import edu.depauw.dep10.simulator2.Operation;
import edu.depauw.dep10.simulator2.Shutdown;
import edu.depauw.dep10.simulator2.State;
import edu.depauw.dep10.simulator2.Table;
import edu.depauw.dep10.simulator2.common.ClockDevice;
import edu.depauw.dep10.simulator2.common.PlainMemoryDevice;
import edu.depauw.dep10.simulator2.common.ProtectedMemoryDevice;
import edu.depauw.dep10.simulator2.common.RegisterFile;
import edu.depauw.dep10.simulator2.common.ShutdownDevice;
import edu.depauw.dep10.simulator2.common.StreamingConsoleDevice;
import edu.depauw.dep10.simulator2.pep10.Pep10Machine;
import edu.depauw.dep10.simulator2.pep10.Pep10Table;
import edu.depauw.dep10.util.Word;

/**
 * Configuration class for the DeP10 machine: Pep/10 with the extension
 * instructions, the H register, and the real time clock.
 */
public class Dep10Machine implements Machine {
    private static final int MEMORY_SIZE = 65536;

    /** The real time clock occupies the 16-byte slice 0xFF00 to 0xFF0F of the I/O page. */
    public static final Word CLOCK = Word.of(0xFF00);

    private static final ExtensibleTable TABLE;

    private final InputStream in;
    private final PrintStream out;
    private final PrintStream err;

    static {
        TABLE = new ExtensibleTable(Pep10Table.UNIMPLEMENTED);
        Dep10Table.installDep10(TABLE);
    }

    /**
     * A machine whose console is connected to the standard streams.
     */
    public Dep10Machine() {
        this(System.in, System.out, System.err);
    }

    /**
     * A machine whose console reads characters from the given input stream and
     * writes them to the given output stream. Faults and other errors are reported
     * to the error stream.
     */
    public Dep10Machine(InputStream in, PrintStream out, PrintStream err) {
        this.in = in;
        this.out = out;
        this.err = err;
    }

    @Override
    public Table getTable() {
        return TABLE;
    }

    @Override
    public Dep10State init(Image image) {
        var memory = new ProtectedMemoryDevice(new PlainMemoryDevice(MEMORY_SIZE));
        var registerFile = new RegisterFile(Dep10Registers.DESCRIPTOR);
        var state = new Dep10State(memory, registerFile);

        var console = new StreamingConsoleDevice(Pep10Machine.CHARIN, in, out);
        var shutdown = new ShutdownDevice(Pep10Machine.SHUTDOWN);

        state.mount(Pep10Machine.CHARIN, console);
        state.mount(Pep10Machine.SHUTDOWN, shutdown);
        state.mount(CLOCK, new ClockDevice(CLOCK));

        image.loadInto(memory);
        initializeRegisters(state);

        return state;
    }

    @Override
    public Dep10DebugState initDebug(Image image) {
        var memory = new ProtectedMemoryDevice(new PlainMemoryDevice(MEMORY_SIZE));
        var registerFile = new RegisterFile(Dep10Registers.DESCRIPTOR);
        var state = new Dep10DebugState(memory, registerFile);

        var console = new StreamingConsoleDevice(Pep10Machine.CHARIN, in, out);
        var shutdown = new ShutdownDevice(Pep10Machine.SHUTDOWN);

        state.mount(Pep10Machine.CHARIN, console);
        state.mount(Pep10Machine.SHUTDOWN, shutdown);
        state.mount(CLOCK, new ClockDevice(CLOCK));

        image.loadInto(memory);
        initializeRegisters(state);
        state.getStep(); // Clear the trace after initialization

        return state;
    }

    private void initializeRegisters(Dep10Registers state) {
        try {
            state.setPC(state.readW(Pep10Machine.INITIAL_PC));
            state.setSP(state.readW(Pep10Machine.INITIAL_SP));
        } catch (Fault fault) {
            err.println("Unable to initialize machine registers: " + fault.getMessage());
        }
    }

    @Override
    public Operation fetch(State state) throws Fault {
        var s = (Dep10Registers) state;

        var first = s.fetchB(s.getPC());
        s.setPC(s.getPC().plus(1));
        s.setOpCode(first);

        var op = TABLE.getOp(first);
        if (op instanceof ExtensibleTable.Prefix prefix) {
            var second = s.fetchB(s.getPC());
            s.setPC(s.getPC().plus(1));
            s.setIR1(Word.of((first.value() << 8) | second.value()));
            op = prefix.getTable().getOp(second);
        }

        return op;
    }

    @Override
    public void handle(Fault fault, State state) {
        // TODO cause a trap instead
        if (!(fault instanceof Shutdown)) {
            err.println(fault.getMessage());
        }
        state.pause();
    }
}
