package com.issbr.logsim.ui;

import com.issbr.logsim.core.*;

import java.util.ArrayList;
import java.util.List;

/** A gate that internally contains a Board. Exposes selected internal pins as I/Os. */
public final class CompositeChip implements Node {
    public record PinBinding(String name, Pin internalPin) {}

    private final String displayName;
    private final Board internal;
    private final List<Pin> ins = new ArrayList<>();
    private final List<Pin> outs = new ArrayList<>();
    private final List<PinBinding> inBindings;
    private final List<PinBinding> outBindings;

    public CompositeChip(String name, Board internal, List<PinBinding> ins, List<PinBinding> outs) {
        this.displayName = name;
        this.internal = internal;
        this.inBindings = ins;
        this.outBindings = outs;

        // external pins (width = 1 for now)
        for (PinBinding b : ins)  this.ins.add(new Pin(Pin.Kind.INPUT, 1, b.name()));
        for (PinBinding b : outs) this.outs.add(new Pin(Pin.Kind.OUTPUT, 1, b.name()));
    }

    @Override public List<Pin> inputs()  { return ins; }
    @Override public List<Pin> outputs() { return outs; }
    @Override public String name()       { return displayName; }

    @Override
    public void evaluate() {
        // copy external inputs into internal pins
        for (int i=0;i<ins.size() && i<inBindings.size();i++) {
            int v = ins.get(i).signal().value() & 1;
            Pin ip = inBindings.get(i).internalPin();
            ip.setSignal(Signal.ofWidth(1, v));
        }
        // tick the internal board once (combinational step)
        internal.tick();
        // copy designated internal outputs to external outputs
        for (int i=0;i<outs.size() && i<outBindings.size();i++) {
            int v = outBindings.get(i).internalPin().signal().value() & 1;
            outs.get(i).setSignal(Signal.ofWidth(1, v));
        }
    }
}
