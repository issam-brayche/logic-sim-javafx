package com.issbr.logsim.core;

public record Signal(int width, int value) {
    public Signal {
        if (width <= 0) throw new IllegalArgumentException("width must be > 0");
        int mask = width >= 31 ? -1 : ((1 << width) - 1);
        value = value & mask;
    }
    public static Signal ofWidth(int w, int v) { return new Signal(w, v); }
    public boolean bit(int i) { return ((value >> i) & 1) == 1; }
    public Signal withValue(int v) { return new Signal(width, v); }
}
