package edu.depauw.dep10.simulator2.pep10;

import java.io.InputStream;
import java.io.PrintStream;

import edu.depauw.dep10.simulator2.Fault;
import edu.depauw.dep10.simulator2.Image;
import edu.depauw.dep10.simulator2.Machine;
import edu.depauw.dep10.simulator2.Operation;
import edu.depauw.dep10.simulator2.Shutdown;
import edu.depauw.dep10.simulator2.State;
import edu.depauw.dep10.simulator2.Table;
import edu.depauw.dep10.simulator2.common.PlainMemoryDevice;
import edu.depauw.dep10.simulator2.common.ProtectedMemoryDevice;
import edu.depauw.dep10.simulator2.common.RegisterFile;
import edu.depauw.dep10.simulator2.common.ShutdownDevice;
import edu.depauw.dep10.simulator2.common.StreamingConsoleDevice;
import edu.depauw.dep10.util.Word;

/**
 * Configuration class for the basic Pep/10 machine from Warford.
 */
public class Pep10Machine implements Machine {
    private static final int MEMORY_SIZE = 65536;

    public static final Word TRAP_HANDLER_POINTER = Word.of(0xFFF7);
    public static final Word INITIAL_PC = Word.of(0xFFF9);
    public static final Word INITIAL_SP = Word.of(0xFFFB);
    public static final Word CHARIN = Word.of(0xFFFD);
    public static final Word CHAROUT = Word.of(0xFFFE);
    public static final Word SHUTDOWN = Word.of(0xFFFF);

    private static final Table TABLE;

    private final InputStream in;
    private final PrintStream out;
    private final PrintStream err;

    static {
        TABLE = new Table(Pep10Table.UNIMPLEMENTED);
        Pep10Table.installPep10Base(TABLE);
    }

    /**
     * A machine whose console is connected to the standard streams.
     */
    public Pep10Machine() {
        this(System.in, System.out, System.err);
    }

    /**
     * A machine whose console reads characters from the given input stream and
     * writes them to the given output stream. Faults and other errors are reported
     * to the error stream.
     */
    public Pep10Machine(InputStream in, PrintStream out, PrintStream err) {
        this.in = in;
        this.out = out;
        this.err = err;
    }

    @Override
    public Table getTable() {
        return TABLE;
    }

    @Override
    public Pep10State init(Image image) {
        var memory = new ProtectedMemoryDevice(new PlainMemoryDevice(MEMORY_SIZE));
        var registerFile = new RegisterFile(Pep10Registers.DESCRIPTOR);
        var state = new Pep10State(memory, registerFile);

        var console = new StreamingConsoleDevice(CHARIN, in, out);
        var shutdown = new ShutdownDevice(SHUTDOWN);

        state.mount(CHARIN, console);
        state.mount(SHUTDOWN, shutdown);

        image.loadInto(memory);
        initializeRegisters(state);

        return state;
    }

    @Override
    public Pep10DebugState initDebug(Image image) {
        var memory = new ProtectedMemoryDevice(new PlainMemoryDevice(MEMORY_SIZE));
        var registerFile = new RegisterFile(Pep10Registers.DESCRIPTOR);
        var state = new Pep10DebugState(memory, registerFile);

        var console = new StreamingConsoleDevice(CHARIN, in, out);
        var shutdown = new ShutdownDevice(SHUTDOWN);

        state.mount(CHARIN, console);
        state.mount(SHUTDOWN, shutdown);

        image.loadInto(memory);
        initializeRegisters(state);
        state.getStep(); // Clear the trace after initialization

        return state;
    }

    private void initializeRegisters(Pep10Registers state) {
        try {
            state.setPC(state.readW(INITIAL_PC));
            state.setSP(state.readW(INITIAL_SP));
        } catch (Fault fault) {
            err.println("Unable to initialize machine registers: " + fault.getMessage());
        }
    }

    @Override
    public Operation fetch(State state) throws Fault {
        var s = (Pep10Registers) state;

        s.setOpCode(s.fetchB(s.getPC()));
        s.setPC(s.getPC().plus(1));

        return TABLE.getOp(s.getOpCode());
    }

    @Override
    public void handle(Fault fault, State state) {
        if (!(fault instanceof Shutdown)) {
            err.println(fault.getMessage());
        }
        state.pause();
    }
}
