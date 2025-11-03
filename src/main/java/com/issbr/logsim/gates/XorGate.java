package com.issbr.logsim.gates;

import com.issbr.logsim.core.*;

import java.util.List;

public final class XorGate implements Node {
    private final Pin a = new Pin(Pin.Kind.INPUT, 1);
    private final Pin b = new Pin(Pin.Kind.INPUT, 1);
    private final Pin out = new Pin(Pin.Kind.OUTPUT, 1);

    @Override public List<Pin> inputs()  { return List.of(a, b); }
    @Override public List<Pin> outputs() { return List.of(out); }
    @Override public String name()       { return "XOR"; }

    @Override
    public void evaluate() {
        int v = (a.signal().value() & 1) ^ (b.signal().value() & 1);
        out.setSignal(Signal.ofWidth(1, v));
    }

    public Pin inA() { return a; }
    public Pin inB() { return b; }
    public Pin out() { return out; }
}
