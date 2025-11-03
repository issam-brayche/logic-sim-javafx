package com.issbr.logsim.core;

public final class Wire {
    private final Pin from;
    private final Pin to;

    public Wire(Pin from, Pin to) {
        if (from.kind() != Pin.Kind.OUTPUT) throw new IllegalArgumentException("from must be OUTPUT");
        if (to.kind() != Pin.Kind.INPUT) throw new IllegalArgumentException("to must be INPUT");
        if (from.width() != to.width()) throw new IllegalArgumentException("width mismatch");
        this.from = from;
        this.to = to;
        from.connections().add(this);
        to.connections().add(this);
    }

    public Pin from() { return from; }
    public Pin to() { return to; }
    public void propagate() { to.setSignal(from.signal()); }
}
