package com.qtutils.client.server;

/**
 * How long to wait before asking the server again. The wait grows with each failure in a row, so a
 * server that is down is left alone.
 */
public final class Backoff {

    private final long waitMs;
    private final int most;
    private int failures;

    /**
     * Creates the wait.
     *
     * @param waitMs the wait after one failure
     * @param most   how many times longer the wait can get
     */
    public Backoff(long waitMs, int most) {
        this.waitMs = waitMs;
        this.most = most;
    }

    //Whether the next failure is the first in a row, the only one worth a line in the log
    public synchronized boolean isWorking() {
        return failures == 0;
    }

    public synchronized void succeeded() {
        failures = 0;
    }

    //Counts a failure and returns how long to wait now
    public synchronized long failed() {
        failures = Math.min(failures + 1, most);
        return waitMs * failures;
    }
}
