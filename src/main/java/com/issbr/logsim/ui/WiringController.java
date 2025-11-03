package com.issbr.logsim.ui;

public final class WiringController {
    private final CanvasPane canvas;
    private PinView pending = null;
    private PinView hoverPin = null;

    public WiringController(CanvasPane canvas) { this.canvas = canvas; }

    public void onPinClicked(PinView pv) {
        if (pending == null) {
            pending = pv;
            if (canvas.isManualWiring()) {
                var start = canvas.layerPointForPin(pv);
                canvas.startManualPath(start);   // exact center in layer coords
            }
            pv.setScaleX(1.2); pv.setScaleY(1.2);
            return;
        }
        if (pending == pv) {
            pending.setScaleX(1.0); pending.setScaleY(1.0);
            pending = null;
            canvas.clearGhost();
            return;
        }
        // enforce OUTPUT -> INPUT
        PinView from = pending, to = pv;
        if (from.isInput() || !to.isInput()) { var tmp=from; from=to; to=tmp; }

        canvas.finishConnection(from, to);   // (see CanvasPane below)
        from.setScaleX(1.0); from.setScaleY(1.0);
        pending = null;
    }

    public boolean isPending() { return pending != null; }
    public PinView getPending() { return pending; }

    public void setHoverPin(PinView pv) { hoverPin = pv; }
    public PinView getHoverPin() { return hoverPin; }
}

/*public final class WiringController {
    private final CanvasPane canvas;
    private PinView pending = null;

    public WiringController(CanvasPane canvas) { this.canvas = canvas; }

    public void onPinClicked(PinView pv) {
        if (pending == null) {
            pending = pv; // first endpoint
            pv.setScaleX(1.2); pv.setScaleY(1.2);
            return;
        }
        // second click
        if (pending == pv) { // cancel
            pending.setScaleX(1.0); pending.setScaleY(1.0);
            pending = null; return;
        }
        // enforce direction: OUTPUT -> INPUT
        if (pending.isInput() || !pv.isInput()) {
            // swap so (from=OUTPUT, to=INPUT)
            var a = pending; pending = pv; pv = a;
        }
        canvas.connectPins(pending, pv);
        pending.setScaleX(1.0); pending.setScaleY(1.0);
        pending = null;
    }
}*/