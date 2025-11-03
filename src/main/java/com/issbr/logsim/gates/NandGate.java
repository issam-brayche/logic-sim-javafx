package com.issbr.logsim.gates;

import com.issbr.logsim.core.*;

import java.util.List;

public final class NandGate implements Node {
    private final Pin a = new Pin(Pin.Kind.INPUT, 1, "A");
    private final Pin b = new Pin(Pin.Kind.INPUT, 1, "B");
    private final Pin out = new Pin(Pin.Kind.OUTPUT, 1, "OUT");

    @Override public List<Pin> inputs()  { return List.of(a, b); }
    @Override public List<Pin> outputs() { return List.of(out); }
    @Override public String name()       { return "NAND"; }

    @Override
    public void evaluate() {
        int va = a.signal().value() & 1;
        int vb = b.signal().value() & 1;
        int v  = (~(va & vb)) & 1;           // NAND = NOT(AND)
        out.setSignal(Signal.ofWidth(1, v));
    }

    public Pin inA() { return a; }
    public Pin inB() { return b; }
    public Pin out() { return out; }
}
