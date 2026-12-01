package edu.depauw.dep10.simulator2;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import edu.depauw.dep10.simulator2.common.StoppableInputStream;
import edu.depauw.dep10.simulator2.dep10.Dep10Machine;
import edu.depauw.dep10.simulator2.pep10.Pep10Image;
import edu.depauw.dep10.simulator2.pep10.Pep10Machine;
import edu.depauw.dep10.simulator2.pep10.Pep10Registers;

/**
 * What the GUI needs from the controllers and the console.
 */
public class GuiSupportTest {
    private static final String VECTORS = "[FFF9] 00 00 FB 8F";

    /** LDWA 5,i; ADDA 3,i; then shut down. */
    private static Image program(Machine machine) {
        var table = machine.getTable();
        var ldwa = table.lookup("ldwa", "i");
        var adda = table.lookup("adda", "i");
        var stba = table.lookup("stba", "d");
        var image = new Pep10Image();
        image.addString(String.format("%02X 00 05 %02X 00 03 %02X FF FF %s", ldwa, adda, stba, VECTORS));
        return image;
    }

    private static int a(State state) {
        return ((Pep10Registers) state).getA().value();
    }

    @Test
    public void debugControllerStartsPausedBeforeTheFirstInstruction() {
        var machine = new Pep10Machine();
        var control = new DebugController(machine, program(machine));
        control.runPaused();

        assertTrue(control.isPaused());
        assertEquals(0, ((Pep10Registers) control.getState()).getPC().value());
        assertEquals(0, a(control.getState()));
    }

    @Test
    public void steppingForwardAndBackWorksFromAPausedStart() {
        var machine = new Pep10Machine();
        var control = new DebugController(machine, program(machine));
        control.runPaused();

        control.stepForward();
        assertEquals(5, a(control.getState()));
        control.stepForward();
        assertEquals(8, a(control.getState()));
        assertEquals(2, control.getTrace().size());

        control.stepReverse();
        assertEquals(5, a(control.getState()));
        control.stepReverse();
        assertEquals(0, a(control.getState()));
        assertEquals(0, control.getTrace().size());
    }

    @Test
    public void resumeRunsToTheBreakpointAndPauses() throws Exception {
        var machine = new Pep10Machine();
        var control = new DebugController(machine, program(machine));
        control.addBreakPoint(state -> ((Pep10Registers) state).getPC().value() == 3);
        control.runPaused();

        var done = new java.util.concurrent.CountDownLatch(1);
        control.resume(state -> done.countDown());
        assertTrue(done.await(5, java.util.concurrent.TimeUnit.SECONDS));

        assertEquals(3, ((Pep10Registers) control.getState()).getPC().value());
        assertEquals(5, a(control.getState()));
    }

    @Test
    public void stoppedInputEndsAWaitingReadWithoutAnError() throws Exception {
        var pipeOut = new PipedOutputStream();
        InputStream pipeIn = new PipedInputStream(pipeOut);
        var stoppable = new StoppableInputStream(pipeIn);

        var err = new ByteArrayOutputStream();
        var errStream = new PrintStream(err, true, StandardCharsets.UTF_8);
        var machine = new Pep10Machine(stoppable, new PrintStream(new ByteArrayOutputStream()), errStream);

        // LDBA 0xFFFD,d: wait for a character
        var ldba = machine.getTable().lookup("ldba", "d");
        var image = new Pep10Image();
        image.addString(String.format("%02X FF FD %s", ldba, VECTORS));
        var control = new PlainController(machine, image);
        control.run(null);

        Thread.sleep(100); // let the machine block on the read
        assertTrue(control.getState().isRunning());

        stoppable.stop();
        control.pause();

        assertFalse(control.getState().isRunning());
        assertEquals("", err.toString(StandardCharsets.UTF_8));
    }

    @Test
    public void stoppableInputPassesBytesThroughAndThenThrowsOnceStopped() throws Exception {
        var stoppable = new StoppableInputStream(new ByteArrayInputStream(new byte[] { 65, 66 }));

        assertEquals(65, stoppable.read());
        assertEquals(66, stoppable.read());

        stoppable.stop();
        try {
            stoppable.read();
            assertTrue(false);
        } catch (InterruptedIOException e) {
            assertTrue(true);
        }
    }

    @Test
    public void dep10MachineAlsoHasAGettableStateAfterARun() throws Exception {
        var machine = new Dep10Machine();
        var control = new PlainController(machine, program(machine));
        var done = new java.util.concurrent.CountDownLatch(1);
        control.run(state -> done.countDown());
        assertTrue(done.await(5, java.util.concurrent.TimeUnit.SECONDS));

        assertEquals(8, a(control.getState()));
    }

    @Test
    public void outputIsFlushedBeforeTheConsoleWaitsForInput() throws Exception {
        var flushes = new int[1];
        var counting = new java.io.OutputStream() {
            @Override
            public void write(int b) {
            }

            @Override
            public void flush() {
                flushes[0]++;
            }
        };
        var out = new PrintStream(counting, false, StandardCharsets.UTF_8);
        var machine = new Pep10Machine(new ByteArrayInputStream(new byte[] { 65 }), out, out);
        var state = machine.init(program(machine));

        out.print("Name: "); // a prompt with no newline
        assertEquals(0, flushes[0]);
        state.readB(Pep10Machine.CHARIN);
        assertTrue(flushes[0] > 0);
    }

    @Test
    public void debugControllerKeepsOnlyTheMostRecentSteps() {
        var machine = new Pep10Machine();
        var br = machine.getTable().lookup("br", "i");
        var image = new Pep10Image();
        image.addString(String.format("%02X 00 00 %s", br, VECTORS));
        var control = new DebugController(machine, image);
        control.runPaused();

        for (int i = 0; i < DebugController.MAX_STEPS + 10; i++) {
            control.stepForward();
        }
        assertEquals(DebugController.MAX_STEPS, control.getTrace().size());

        control.stepReverse();
        assertEquals(DebugController.MAX_STEPS - 1, control.getTrace().size());
    }
}
