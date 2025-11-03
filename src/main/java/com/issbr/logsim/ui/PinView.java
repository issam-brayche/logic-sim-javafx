package com.issbr.logsim.ui;

import com.issbr.logsim.core.Pin;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

public final class PinView extends Circle {
    private final Pin pin;
    private final boolean inputSide;

    public PinView(Pin pin, boolean inputSide) {
        super(6, Color.web("#111"));
        setStroke(Color.BLACK);
        this.pin = pin;
        this.inputSide = inputSide;
        refreshColor();
    }
    public Pin getPin() { return pin; }
    public boolean isInput() { return inputSide; }
    public void refreshColor() {
        int bit = pin.signal().value() & 1;
        setFill(bit==1 ? Color.web("#ff5b6b") : Color.web("#111"));
    }
}
