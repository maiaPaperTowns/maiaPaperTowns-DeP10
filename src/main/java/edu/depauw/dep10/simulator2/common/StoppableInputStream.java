package edu.depauw.dep10.simulator2.common;

import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;

/**
 * An input stream for a console that a person types into. A read waits until a
 * byte is available, like any blocking stream, but another thread can call
 * {@link #stop()} to make the waiting read (and every later one) throw an
 * {@link InterruptedIOException}, so that a program that is waiting for input
 * can still be stopped.
 */
public class StoppableInputStream extends InputStream {
    private static final int POLL_MILLIS = 10;

    private final InputStream in;
    private volatile boolean stopped;

    public StoppableInputStream(InputStream in) {
        this.in = in;
        this.stopped = false;
    }

    /**
     * Make any read, current or future, throw {@link InterruptedIOException}.
     */
    public void stop() {
        stopped = true;
    }

    @Override
    public int read() throws IOException {
        while (!stopped) {
            if (in.available() > 0) {
                return in.read();
            }
            try {
                Thread.sleep(POLL_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new InterruptedIOException("Interrupted");
            }
        }
        throw new InterruptedIOException("Stopped");
    }

    @Override
    public int available() throws IOException {
        return in.available();
    }
}
