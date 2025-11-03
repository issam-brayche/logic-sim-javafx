package com.issbr.logsim.core;

import java.util.ArrayList;
import java.util.List;

public final class Board {
    private final List<Node> nodes = new ArrayList<>();
    private final List<Wire> wires = new ArrayList<>();

    public <T extends Node> T addNode(T n) {
        nodes.add(n);
        // register back-refs owner
        n.inputs().forEach(p -> p.setOwner(n));
        n.outputs().forEach(p -> p.setOwner(n));
        return n;
    }
    public Wire connect(Pin out, Pin in) {
        Wire w = new Wire(out, in);
        wires.add(w);
        return w;
    }
    public List<Node> nodes() { return nodes; }
    public List<Wire> wires() { return wires; }

    /** Trivial synchronous tick: propagate then evaluate all. */
    public void tick() {
        // First propagate all wires (based on last outputs)
        wires.forEach(Wire::propagate);
        // Then evaluate all nodes once (topo order would be ideal; here ok for acyclic demo)
        for (Node n : nodes) n.evaluate();
    }

    public void removeWire(Wire w) {
        if (w == null) return;
        wires.remove(w);
        w.from().connections().remove(w);
        w.to().connections().remove(w);
    }

    public void removeNode(Node n) {
        if (n == null) return;
        // remove any connected wires first
        var toRemove = new java.util.ArrayList<Wire>();
        for (Wire w : wires) {
            if (w.from().owner() == n || w.to().owner() == n) toRemove.add(w);
        }
        toRemove.forEach(this::removeWire);
        nodes.remove(n);
    }
}
