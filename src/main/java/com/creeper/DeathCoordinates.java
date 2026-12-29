package com.creeper;

public final class DeathCoordinates {
    public static final class Marker {
        public String dimension;
        public int x, y, z;
        public long time;

        public Marker() {}

        public Marker(String dimension, int x, int y, int z, long time) {
            this.dimension = dimension;
            this.x = x;
            this.y = y;
            this.z = z;
            this.time = time;
        }
    }

    private DeathCoordinates() {}
}
