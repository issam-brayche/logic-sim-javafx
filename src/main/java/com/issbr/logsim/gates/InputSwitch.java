package com.issbr.logsim.gates;

import com.issbr.logsim.core.*;

import java.util.List;

public final class InputSwitch implements Node {
    private final Pin out = new Pin(Pin.Kind.OUTPUT, 1);
    private int state = 0;

    public void toggle() {
        state = state == 0 ? 1 : 0;
        out.setSignal(Signal.ofWidth(1, state));
    }
    public void set(int v) {
        state = (v & 1);
        out.setSignal(Signal.ofWidth(1, state));
    }
    public int state() { return state; }

    @Override public List<Pin> inputs() { return List.of(); }
    @Override public List<Pin> outputs() { return List.of(out); }
    @Override public String name() { return "SW"; }
    @Override public void evaluate() { /* outputs already set by toggle/set */ }

    public Pin out() { return out; }
}
