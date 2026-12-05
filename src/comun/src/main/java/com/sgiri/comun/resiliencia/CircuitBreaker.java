package com.sgiri.comun.resiliencia;

/** Disyuntor simple: cerrado, abierto y semiabierto. */
public class CircuitBreaker {

    private final int threshold;
    private final long recoveryMillis;
    private int failures;
    private long openUntil;

    public CircuitBreaker(int threshold, long recoveryMillis) {
        this.threshold = threshold;
        this.recoveryMillis = recoveryMillis;
    }

    public synchronized boolean allow() {
        if (openUntil == 0L) {
            return true;
        }
        if (System.currentTimeMillis() >= openUntil) {
            openUntil = 0L;
            failures = threshold - 1;
            return true;
        }
        return false;
    }

    public synchronized void success() {
        failures = 0;
        openUntil = 0L;
    }

    public synchronized void failure() {
        failures++;
        if (failures >= threshold) {
            openUntil = System.currentTimeMillis() + recoveryMillis;
        }
    }
}
