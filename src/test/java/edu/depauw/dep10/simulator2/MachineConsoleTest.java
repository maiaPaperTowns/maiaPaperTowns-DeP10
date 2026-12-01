package edu.depauw.dep10.simulator2;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import edu.depauw.dep10.simulator2.dep10.Dep10Machine;
import edu.depauw.dep10.simulator2.pep10.Pep10Image;
import edu.depauw.dep10.simulator2.pep10.Pep10Machine;

/**
 * The console of a machine reads from and writes to the streams it is given,
 * and faults are reported on its error stream.
 */
public class MachineConsoleTest {
    private static final String VECTORS = "[FFF9] 00 00 FB 8F"; // initial PC = 0000, initial SP = FB8F

    private ByteArrayOutputStream outBytes = new ByteArrayOutputStream();
    private ByteArrayOutputStream errBytes = new ByteArrayOutputStream();

    private PrintStream out = new PrintStream(outBytes, true, StandardCharsets.UTF_8);
    private PrintStream err = new PrintStream(errBytes, true, StandardCharsets.UTF_8);

    private static ByteArrayInputStream input(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }

    /** Copy one character from the input to the output, then shut down. */
    private static Image echo(Machine machine) {
        var table = machine.getTable();
        var ldba = table.lookup("ldba", "d");
        var stba = table.lookup("stba", "d");
        var object = String.format("%02X FF FD %02X FF FE %02X FF FF", ldba, stba, stba);
        var image = new Pep10Image();
        image.addString(object + " " + VECTORS);
        return image;
    }

    private static void runToHalt(Machine machine, State state) {
        state.run();
        while (state.isRunning()) {
            try {
                var op = machine.fetch(state);
                state.setOperation(op);
                op.execute(state);
                state.tick();
            } catch (Fault fault) {
                machine.handle(fault, state);
            }
        }
    }

    @Test
    public void pep10MachineEchoesFromItsStreams() {
        var machine = new Pep10Machine(input("A"), out, err);
        var state = machine.init(echo(machine));
        runToHalt(machine, state);

        assertEquals("A", outBytes.toString(StandardCharsets.UTF_8));
        assertEquals("", errBytes.toString(StandardCharsets.UTF_8));
    }

    @Test
    public void dep10MachineEchoesFromItsStreams() {
        var machine = new Dep10Machine(input("B"), out, err);
        var state = machine.init(echo(machine));
        runToHalt(machine, state);

        assertEquals("B", outBytes.toString(StandardCharsets.UTF_8));
        assertEquals("", errBytes.toString(StandardCharsets.UTF_8));
    }

    @Test
    public void dep10DebugMachineAlsoUsesItsStreams() {
        var machine = new Dep10Machine(input("C"), out, err);
        var state = machine.initDebug(echo(machine));
        runToHalt(machine, state);

        assertEquals("C", outBytes.toString(StandardCharsets.UTF_8));
    }

    @Test
    public void faultsAreReportedOnTheErrorStream() {
        var machine = new Pep10Machine(input(""), out, err);
        var state = machine.init(echo(machine));
        state.run();

        machine.handle(new Fault("Invalid address"), state);

        assertFalse(state.isRunning());
        assertTrue(errBytes.toString(StandardCharsets.UTF_8).contains("Invalid address"));
        assertEquals("", outBytes.toString(StandardCharsets.UTF_8));
    }
}
