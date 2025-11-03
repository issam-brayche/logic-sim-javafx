package com.issbr.logsim.core;

import java.util.List;

public interface Node {
    List<Pin> inputs();
    List<Pin> outputs();
    void evaluate(); // compute outputs from inputs
    String name();
}
