package com.issbr.logsim.gates;

import com.issbr.logsim.core.Node;
import com.issbr.logsim.core.Pin;
import com.issbr.logsim.core.Signal;

import java.util.List;

public class Or3Gate implements Node {
    private final Pin a = new Pin(Pin.Kind.INPUT, 1);
    private final Pin b = new Pin(Pin.Kind.INPUT, 1);
    private final Pin c = new Pin(Pin.Kind.INPUT, 1);
    private final Pin out = new Pin(Pin.Kind.OUTPUT, 1);

    @Override public List<Pin> inputs() { return List.of(a, b, c); }
    @Override public List<Pin> outputs() { return List.of(out); }
    @Override public String name() { return "OR3"; }

    @Override public void evaluate() {
        int vOr1 = (a.signal().value() & 1) | (b.signal().value() & 1);
        int vOr2 = (c.signal().value() & 1) | (vOr1 & 1);
        out.setSignal(Signal.ofWidth(1, vOr2));
    }

    public Pin inA() { return a; }
    public Pin inB() { return b; }
    public Pin inC() { return c; }
    public Pin out() { return out; }
}
