package com.issbr.logsim.gates;

import com.issbr.logsim.core.*;

import java.util.List;

public final class NotGate implements Node {
    private final Pin in = new Pin(Pin.Kind.INPUT, 1);
    private final Pin out = new Pin(Pin.Kind.OUTPUT, 1);
    @Override public List<Pin> inputs() { return List.of(in); }
    @Override public List<Pin> outputs() { return List.of(out); }
    @Override public String name() { return "NOT"; }
    @Override public void evaluate() {
        int v = (in.signal().value() & 1) == 1 ? 0 : 1;
        out.setSignal(Signal.ofWidth(1, v));
    }
    public Pin in() { return in; }
    public Pin out() { return out; }
}
