package com.issbr.logsim.gates;

import com.issbr.logsim.core.*;

import java.util.List;

public final class OutputLamp implements Node {
    private final Pin in = new Pin(Pin.Kind.INPUT, 1);
    private int last = 0;

    @Override public List<Pin> inputs() { return List.of(in); }
    @Override public List<Pin> outputs() { return List.of(); }
    @Override public String name() { return "LAMP"; }

    @Override public void evaluate() {
        last = in.signal().value() & 1;
    }

    public Pin in() { return in; }
    public int value() { return last; }
}
