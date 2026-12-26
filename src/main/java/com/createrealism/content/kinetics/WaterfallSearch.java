package com.createrealism.content.kinetics;

import java.util.Comparator;
import java.util.PriorityQueue;

/** Search chunks in order of their minimum horizontal distance to the origin. */
final class WaterfallSearch {
    record Chunk(int x, int z, long minDistanceSq) {}
    record Match(int x, int y, int z, int drop, long distanceSq) {}

    private final int x, z;
    private final PriorityQueue<Chunk> chunks = new PriorityQueue<>(
            Comparator.comparingLong(Chunk::minDistanceSq).thenComparingInt(Chunk::x).thenComparingInt(Chunk::z));
    private long limitSq;
    private Match best;

    WaterfallSearch(int x, int z, int radius) {
        this.x = x;
        this.z = z;
        limitSq = (long) radius * radius;
        offer(x >> 4, z >> 4);
    }

    private void offer(int cx, int cz) {
        int left = cx << 4, top = cz << 4;
        long dx = Math.max(0, Math.max(left - x, x - left - 15));
        long dz = Math.max(0, Math.max(top - z, z - top - 15));
        long distance = dx * dx + dz * dz;
        if (distance <= limitSq) chunks.add(new Chunk(cx, cz, distance));
    }

    Chunk next() {
        Chunk next = chunks.peek();
        return next != null && next.minDistanceSq <= limitSq ? next : null;
    }

    void consider(int poolX, int poolY, int poolZ, int drop) {
        long dx = poolX - x, dz = poolZ - z;
        long distance = dx * dx + dz * dz;
        if (distance > limitSq || best != null && distance == limitSq && drop <= best.drop) return;
        best = new Match(poolX, poolY, poolZ, drop, distance);
        limitSq = distance;
    }

    void advance() {
        // Grow the origin row east/west, then each column north/south.
        // Every chunk has one parent, so no visited set is needed.
        Chunk chunk = chunks.remove();
        int cx = chunk.x, cz = chunk.z;
        if (cz == (z >> 4)) {
            if (cx <= (x >> 4)) offer(cx - 1, cz);
            if (cx >= (x >> 4)) offer(cx + 1, cz);
        }
        if (cz <= (z >> 4)) offer(cx, cz - 1);
        if (cz >= (z >> 4)) offer(cx, cz + 1);
    }

    Match best() {
        return best;
    }
}
