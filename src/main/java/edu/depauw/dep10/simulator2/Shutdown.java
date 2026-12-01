package edu.depauw.dep10.simulator2;

/**
 * The fault raised when a program shuts down the machine normally. A
 * {@link Machine} stops running on this fault without reporting an error.
 */
public class Shutdown extends Fault {
    private static final long serialVersionUID = 3402164437581437258L;

    public Shutdown() {
        super("Shutdown");
    }
}
