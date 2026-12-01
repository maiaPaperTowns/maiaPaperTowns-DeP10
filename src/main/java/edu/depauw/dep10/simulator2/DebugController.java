package edu.depauw.dep10.simulator2;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;

/**
 * A {@link Controller} that maintains a list of {@link Breakpoint}s and allows
 * single-stepping forward and backward through execution.
 */
public class DebugController extends AbstractController {
    private List<Breakpoint> breakpoints;
    /** Most recent steps kept for stepping backward; older ones are dropped so that a runaway program cannot exhaust memory. */
    public static final int MAX_STEPS = 100_000;

    private Deque<Step> steps;

    public DebugController(Machine machine, Image image) {
        super(machine, image);
        this.breakpoints = new ArrayList<>();
    }

    public void clearBreakpoints() {
        breakpoints.clear();
    }

    public void addBreakPoint(Breakpoint breakpoint) {
        breakpoints.add(breakpoint);
    }

    @Override
    public void run(Consumer<State> andThen) {
        pause(); // stop any previous run

        state = machine.initDebug(image);
        steps = new ArrayDeque<>();
        state.run();
        startCycle(andThen);
    }

    /**
     * Start a new execution, as {@link #run(Consumer)} does, but leave it paused
     * before the first instruction. Use {@link #resume(Consumer)} or
     * {@link #stepForward()} to continue.
     */
    public void runPaused() {
        pause(); // stop any previous run
        state = machine.initDebug(image);
        steps = new ArrayDeque<>();
    }

    @Override
    protected void doCycle() {
        while (state.isRunning()) {
            doStep();

            // Check for breakpoints
            for (var breakpoint : breakpoints) {
                if (breakpoint.apply(state)) {
                    state.pause();
                }
            }
        }
    }

    @Override
    protected void doStep() {
        super.doStep();

        // Capture the state changes since the last call to getStep()
        var step = ((DebugState) state).getStep();
        steps.addLast(step);
        if (steps.size() > MAX_STEPS) {
            steps.removeFirst();
        }
    }

    public void stepForward() {
        if (isPaused()) {
            doStep();
        }
    }

    public void stepReverse() {
        if (isPaused() && !steps.isEmpty()) {
            var debugState = (DebugState) state;
            debugState.untick();
            var step = steps.removeLast();
            step.undo(debugState);
        }
    }
    
    public List<String> getTrace() {
        List<String> result = new ArrayList<>();
        
        for (var step : steps) {
            result.add(step.getTrace());
        }
        
        return result;
    }
}
