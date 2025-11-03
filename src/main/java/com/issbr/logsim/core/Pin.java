package com.issbr.logsim.core;

import java.util.ArrayList;
import java.util.List;

public final class Pin {
    public enum Kind { INPUT, OUTPUT }
    private final Kind kind;
    private final int width;
    private Signal signal;
    private final String label;
    private final List<Wire> connections = new ArrayList<>();
    private Node owner;

    public Pin(Kind kind, int width) {
        this.kind = kind;
        this.width = width;
        this.signal = Signal.ofWidth(width, 0);
        this.label = kind.toString() + "_" + width;
    }

    public Pin(Kind kind, int width, String label) {
        this.kind = kind;
        this.width = width;
        this.signal = Signal.ofWidth(width, 0);
        this.label = label;
    }

    void setOwner(Node n) { this.owner = n; }
    public Node owner() { return owner; }
    public Kind kind() { return kind; }
    public int width() { return width; }
    public Signal signal() { return signal; }
    public String label() { return label; }
    public void setSignal(Signal s) {
        if (s.width() != width) throw new IllegalArgumentException("width mismatch");
        this.signal = s;
    }
    public List<Wire> connections() { return connections; }
}
