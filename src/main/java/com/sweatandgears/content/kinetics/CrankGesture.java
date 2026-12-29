package com.sweatandgears.content.kinetics;

public final class CrankGesture {
    private static final int MAX_STRIDE = 16;
    private static final int HISTORY = 3 * MAX_STRIDE + 1;
    private static final double MIN_STEP = 4;
    private static final double MIN_BEND = 3;
    private static final double MIN_TURN = Math.toRadians(7);

    private final double[] x = new double[HISTORY];
    private final double[] y = new double[HISTORY];
    private int head, samples, idleTicks;
    private double pendingX, pendingY, degrees;

    public void move(double dx, double dy) {
        if ((dx == 0 && dy == 0) || !Double.isFinite(dx) || !Double.isFinite(dy)) return;
        idleTicks = 0;
        pendingX += dx;
        pendingY += dy;
        if (Math.hypot(pendingX, pendingY) < MIN_STEP) return;
        int previous = back(1);
        // A reversal starts a fresh arc. Never interpret a return stroke as half a turn.
        if (samples > 0 && pendingX * (x[head] - x[previous]) + pendingY * (y[head] - y[previous]) < 0)
            samples = 0;
        int next = (head + 1) % HISTORY;
        x[next] = x[head] + pendingX;
        y[next] = y[head] + pendingY;
        pendingX = pendingY = 0;
        head = next;
        samples = Math.min(samples + 1, HISTORY - 1);

        // Three consecutive chords must bend the same way. Longer chords smooth
        // pixel quantization on wide circles without assuming a fixed center.
        double turn = 0;
        for (int stride = 1; stride * 3 <= samples; stride *= 2) {
            int b = back(stride), c = back(2 * stride), d = back(3 * stride);
            double ux = x[c] - x[d], uy = y[c] - y[d];
            double vx = x[b] - x[c], vy = y[b] - y[c];
            double wx = x[head] - x[b], wy = y[head] - y[b];
            double first = Math.atan2(ux * vy - uy * vx, ux * vx + uy * vy);
            double last = Math.atan2(vx * wy - vy * wx, vx * wx + vy * wy);
            if (Math.abs(first) > Math.PI / 2 || Math.abs(last) > Math.PI / 2) break;
            if (first * last <= 0 || Math.min(Math.abs(first), Math.abs(last)) < MIN_TURN) continue;
            // Reject shallow bends caused by pixel noise on a straight stroke.
            double spanX = x[head] - x[d], spanY = y[head] - y[d];
            double bend = Math.abs((ux - wx) * spanY - (uy - wy) * spanX);
            if (bend < 2 * MIN_BEND * Math.hypot(spanX, spanY)) continue;
            // These turns span two sample intervals at the selected scale.
            turn = (first + last) / (2 * stride);
            if (Math.abs(first + last) >= Math.PI / 2) break;
        }
        degrees += Math.toDegrees(turn);
    }

    private int back(int count) {
        return (head + HISTORY - count) % HISTORY;
    }

    /** Positive is clockwise in screen coordinates, where mouse Y increases downwards. */
    public double drainDegrees() {
        double result = degrees;
        degrees = 0;
        if (++idleTicks >= 5) reset();
        return result;
    }

    public void reset() {
        head = samples = idleTicks = 0;
        x[0] = y[0] = pendingX = pendingY = degrees = 0;
    }
}
