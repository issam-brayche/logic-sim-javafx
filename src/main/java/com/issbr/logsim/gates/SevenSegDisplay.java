package com.issbr.logsim.gates;

import com.issbr.logsim.core.*;

import java.util.List;

/** 7-seg with sign: inputs = [SIGN, A, B, C, D, E, F, G]; no outputs. */
public final class SevenSegDisplay implements Node {
    private final Pin sign = new Pin(Pin.Kind.INPUT, 1, "SIGN");
    private final Pin a    = new Pin(Pin.Kind.INPUT, 1, "A");
    private final Pin b    = new Pin(Pin.Kind.INPUT, 1, "B");
    private final Pin c    = new Pin(Pin.Kind.INPUT, 1, "C");
    private final Pin d    = new Pin(Pin.Kind.INPUT, 1, "D");
    private final Pin e    = new Pin(Pin.Kind.INPUT, 1, "E");
    private final Pin f    = new Pin(Pin.Kind.INPUT, 1, "F");
    private final Pin g    = new Pin(Pin.Kind.INPUT, 1, "G");

    private final List<Pin> inputs = List.of(sign, a, b, c, d, e, f, g);

    @Override public List<Pin> inputs()  { return inputs; }
    @Override public List<Pin> outputs() { return List.of(); }
    @Override public String name()       { return "7SEG"; }

    @Override
    public void evaluate() {
        // No outputs; UI reads pin states directly to render segments.
        // (If you later want a latched model, you could copy to internal fields here.)
    }

    // Accessors if the UI prefers
    public Pin sign() { return sign; }
    public Pin a() { return a; } public Pin b() { return b; } public Pin c() { return c; }
    public Pin d() { return d; } public Pin e() { return e; } public Pin f() { return f; }
    public Pin g() { return g; }
}
