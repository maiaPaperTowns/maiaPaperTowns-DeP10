package edu.depauw.dep10.simulator2;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import edu.depauw.dep10.simulator2.dep10.Dep10Machine;
import edu.depauw.dep10.simulator2.pep10.Pep10Image;
import edu.depauw.dep10.simulator2.pep10.Pep10Machine;
import edu.depauw.dep10.util.Word;

/**
 * Peeking at memory, as a debugger does, has no side effects.
 */
public class PeekTest {
    private static Image image(String object) {
        var image = new Pep10Image();
        image.addString(object);
        return image;
    }

    @Test
    public void peekReadsMemoryAndWords() {
        var machine = new Pep10Machine();
        var state = machine.init(image("[0100] 12 34 56 [FFF9] 01 00 FB 8F"));

        assertEquals(0x12, state.peekB(Word.of(0x0100)).value());
        assertEquals(0x1234, state.peekW(Word.of(0x0100)).value());
        assertEquals(0x3456, state.peekW(Word.of(0x0101)).value());
    }

    @Test
    public void peekDoesNotConsumeConsoleInput() throws Fault {
        var in = new ByteArrayInputStream("Z".getBytes(StandardCharsets.UTF_8));
        var out = new PrintStream(new ByteArrayOutputStream());
        var machine = new Dep10Machine(in, out, out);
        var state = machine.init(image("[FFF9] 00 00 FB 8F"));

        assertEquals(0, state.peekB(Pep10Machine.CHARIN).value());
        assertEquals('Z', state.readB(Pep10Machine.CHARIN).value());
    }

    @Test
    public void peekWorksThroughProtectedMemory() {
        var machine = new Pep10Machine();
        var state = machine.init(image("[0200] 77 [FFF9] 00 00 FB 8F"));
        // The memory is wrapped in a ProtectedMemoryDevice, and a peek still works
        assertEquals(0x77, state.peekB(Word.of(0x0200)).value());
    }
}
