package edu.depauw.dep10.ui;

import java.util.List;

import edu.depauw.dep10.simulator2.AbstractController;
import edu.depauw.dep10.simulator2.DebugController;
import edu.depauw.dep10.simulator2.Machine;
import edu.depauw.dep10.simulator2.State;
import edu.depauw.dep10.simulator2.common.StoppableInputStream;
import edu.depauw.dep10.simulator2.pep10.Pep10Registers;

/**
 * Connects the buttons of the {@link MainFrame} to a simulator controller: Run
 * (a plain controller), and Debug, Step and Back (a debug controller).
 */
public class GuiController {
    private final Machine machine;
    private final AbstractController control;
    private final DebugController debug; // the same object as control when debugging, otherwise null
    private final StoppableInputStream input; // the typed input, or null if input comes from the batch tab
    private volatile List<Integer> stops = List.of(); // addresses of the breakpoints of the current run
    private volatile boolean userPaused; // true if the Pause button stopped the current run

    GuiController(Machine machine, AbstractController control, DebugController debug, StoppableInputStream input) {
        this.machine = machine;
        this.control = control;
        this.debug = debug;
        this.input = input;
    }

    public Machine getMachine() {
        return machine;
    }

    /**
     * @return the state of the execution, or null before it starts
     */
    public State getState() {
        return control.getState();
    }

    /**
     * @return true if the execution has stopped, either at a breakpoint or by
     *         stepping, or because the program ended
     */
    public boolean isPaused() {
        var state = getState();
        return state != null && !state.isRunning();
    }

    /**
     * Stop the execution for good, even if the program is waiting for input.
     */
    public void end() {
        if (input != null) {
            input.stop();
        }
        control.pause();
    }

    /**
     * Pause the execution. The program may be waiting for input, so this does not
     * wait for the execution to stop; the frame is updated when it does.
     */
    public void pause() {
        userPaused = true;
        new Thread(control::pause).start();
    }

    /**
     * Run from the current state until the next breakpoint or the end of the
     * program.
     */
    public void resume(MainFrame frame, List<Integer> breakpoints) {
        control.pause(); // also clears an execution that has already ended
        userPaused = false;
        setBreakpoints(breakpoints);
        debug.resume(state -> afterRun(frame));
    }

    /**
     * Execute a single instruction.
     */
    public void forward(MainFrame frame) {
        // The instruction may wait for typed input, so keep that off the UI thread
        new Thread(() -> {
            control.pause();
            debug.stepForward();
            showPaused(frame);
        }).start();
    }

    /**
     * Undo a single instruction.
     */
    public void backward(MainFrame frame) {
        control.pause();
        debug.stepReverse();
        showPaused(frame);
    }

    /**
     * Start a debug execution. The machine starts in the OS boot code, so with no
     * breakpoints this runs until the user program starts at address 0, and stops
     * there.
     */
    void startDebug(MainFrame frame, List<Integer> breakpoints) {
        var stops = new java.util.ArrayList<>(breakpoints);
        if (stops.isEmpty()) {
            stops.add(0);
        }

        debug.runPaused();
        var pc = ((Pep10Registers) debug.getState()).getPC().value();

        if (stops.contains(pc)) {
            showPaused(frame);
        } else {
            userPaused = false;
            setBreakpoints(stops);
            debug.resume(state -> afterRun(frame));
        }
    }

    private void setBreakpoints(List<Integer> breakpoints) {
        stops = List.copyOf(breakpoints);
        debug.clearBreakpoints();
        debug.addBreakPoint(state -> stops.contains(((Pep10Registers) state).getPC().value()));
    }

    /**
     * A run from resume or startDebug has stopped. It is either paused (at a
     * breakpoint, or by the Pause button), or finished (the program shut the
     * machine down, or End was pressed).
     */
    private void afterRun(MainFrame frame) {
        var pc = ((Pep10Registers) debug.getState()).getPC().value();

        if (userPaused || stops.contains(pc)) {
            showPaused(frame);
        } else {
            showFinished(frame);
        }
    }

    private void showFinished(MainFrame frame) {
        frame.setController(null);
        frame.source.setStopped();
        frame.statePanel.refresh();
        frame.tracePanel.setContent(String.join("\n", debug.getTrace()));
    }

    /**
     * Show the state, the current line and the trace after a debug execution
     * pauses.
     */
    private void showPaused(MainFrame frame) {
        var state = (Pep10Registers) debug.getState();

        frame.source.setPaused();
        frame.source.showLine(state.getPC().value());
        frame.statePanel.refresh();
        frame.tracePanel.setContent(String.join("\n", debug.getTrace()));
    }
}
