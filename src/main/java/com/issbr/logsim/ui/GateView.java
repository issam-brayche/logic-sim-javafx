package com.issbr.logsim.ui;

import com.issbr.logsim.core.*;
import com.issbr.logsim.gates.*;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.effect.DropShadow;
import javafx.beans.property.StringProperty;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseButton;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Line;


import java.util.ArrayList;
import java.util.List;

public final class GateView extends Group {
    private final Node node;
    private Rectangle body;
    private final Label title = new Label();
    private final List<PinView> pins = new ArrayList<>();
    private final Runnable onStateChanged;

    private Circle lampBulb;
    private DropShadow lampGlow;

    private TextField titleEditor;

    private final List<Polygon> segPolys = new java.util.ArrayList<>(7);
    private Line signBar;


    // --- sizing knobs ---
    private static final double MIN_W_DEFAULT = 110;
    private static final double MIN_H_DEFAULT = 60;
    private static final double MIN_H_7SEG    = 120;   // special taller minimum
    private static final double PAD_Y         = 10;    // top/bottom padding for pins
    private static final double PIN_PITCH_MIN = 18;    // minimum vertical spacing between pins


    public void bindName(StringProperty nameProp) {
        title.textProperty().bindBidirectional(nameProp);

        // double-click to edit
        title.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2) {
                if (titleEditor == null) {
                    titleEditor = new TextField(title.getText());
                    titleEditor.setLayoutX(title.getLayoutX());
                    titleEditor.setLayoutY(title.getLayoutY() - 2);
                    titleEditor.setPrefWidth(90);
                    getChildren().add(titleEditor);

                    titleEditor.setOnAction(ev -> {
                        nameProp.set(titleEditor.getText());
                        getChildren().remove(titleEditor);
                        titleEditor = null;
                    });
                    titleEditor.focusedProperty().addListener((o, was, is) -> {
                        if (!is && titleEditor != null) {
                            nameProp.set(titleEditor.getText());
                            getChildren().remove(titleEditor);
                            titleEditor = null;
                        }
                    });
                }
                if (titleEditor != null) {
                    titleEditor.setText(nameProp.get());
                    titleEditor.requestFocus();
                    titleEditor.selectAll();
                }
            }
        });
    }




    public GateView(Node node, Runnable onStateChanged) {

        // 1) dynamic size based on max(inputs, outputs)
        int inCount  = node.inputs().size();
        int outCount = node.outputs().size();
        int pinRows  = Math.max(1, Math.max(inCount, outCount));

        double minUsable = (pinRows + 1) * PIN_PITCH_MIN;
        double baseMinH  = (node instanceof SevenSegDisplay) ? MIN_H_7SEG : MIN_H_DEFAULT;
        double h = Math.max(baseMinH, minUsable + 2 * PAD_Y);
        double w = MIN_W_DEFAULT;


        this.node = node;
        this.onStateChanged = onStateChanged;
        body = new Rectangle(w, h);
        body.setFill(Color.web("#3a3a3a"));
        body.setStroke(Color.web("#1d1d1d"));
        body.setArcWidth(12); body.setArcHeight(12);

        title.setText(node.name());
        title.setTextFill(Color.WHITE);
        title.setLayoutX(10);
        title.setLayoutY(h/2.0 - 8);

        getChildren().addAll(body, title);

        // build pin views: inputs left, outputs right
        buildPins(node.inputs(), true, w, h);
        buildPins(node.outputs(), false, w, h);

        // special visuals for OutputLamp
        if (node instanceof OutputLamp) {
            // a bulb to the right of the body
            lampBulb = new Circle(14);
            lampBulb.setLayoutX(w + 26);   // offset from the gate box
            lampBulb.setLayoutY(h / 2);
            lampBulb.setStroke(Color.BLACK);
            lampBulb.setFill(Color.web("#222"));         // off by default

            lampGlow = new DropShadow();
            lampGlow.setColor(Color.web("#ffd54a"));
            lampGlow.setRadius(0);                       // off initially
            lampBulb.setEffect(null);

            getChildren().add(lampBulb);
        }

        //special visuals for 7SEG
        if (node instanceof SevenSegDisplay) {
            body.setFill(Color.gray(0.25, 0.5));
            body.setStroke(Color.TRANSPARENT);
            buildSevenSegVisuals();   // draw segments geometry
        }

        // dragging
        enableDrag();
        enableToggleIfSwitch();
        refreshPinColors();
    }


    public javafx.geometry.Bounds getBodyBounds() { return body.getBoundsInLocal(); }

    /** Update special visuals that depend on the node's live signal (e.g., LAMP). */
    private void refreshSpecialVisuals() {
        if (node instanceof OutputLamp lamp && lampBulb != null) {
            // We can read either the latched 'value()' (after a tick) or the current input bit.
            // Using the input bit gives immediate UI feedback even before a tick:
            boolean on = (lamp.in().signal().value() & 1) == 1;

            if (on) {
                lampBulb.setFill(Color.web("#ffd54a"));  // warm yellow
                lampGlow.setRadius(18);
                lampBulb.setEffect(lampGlow);
            } else {
                lampBulb.setFill(Color.web("#222"));
                lampGlow.setRadius(0);
                lampBulb.setEffect(null);
            }
        }
    }

    private void enableToggleIfSwitch() {
        if (node instanceof InputSwitch sw) {
            body.setOnMouseClicked(e -> {
                sw.toggle();
                refreshPinColors();
                onStateChanged.run(); // refresh wire colors
                body.setFill(sw.state() == 1 ? Color.web("#5aa85a") : Color.web("#3a3a3a"));
            });
        }
    }

    private void buildPins(List<Pin> list, boolean inputs, double w, double h) {
        if (list.isEmpty()) return;

        double usableH = h - 2 * PAD_Y;
        double gap = usableH / (list.size() + 1.0);
        double x = inputs ? 0 : w;
        double xOffset = inputs ? -6 : +6;

        for (int i=0;i<list.size();i++) {
            double y = PAD_Y + (i + 1) * gap;
            var pv = new PinView(list.get(i), inputs);
            pv.setLayoutX(x + xOffset);
            pv.setLayoutY(y);
            getChildren().add(pv);
            pins.add(pv);
        }
    }

    private void enableDrag() {
        final var p = new double[]{0,0};
        setOnMousePressed(e -> { setCursor(Cursor.MOVE); p[0]=e.getSceneX()-getLayoutX(); p[1]=e.getSceneY()-getLayoutY(); });
        setOnMouseDragged(e -> { setLayoutX(e.getSceneX()-p[0]); setLayoutY(e.getSceneY()-p[1]); });
        setOnMouseReleased(e -> setCursor(Cursor.DEFAULT));
    }

    public List<PinView> getAllPins() { return pins; }
    public void refreshPinColors() {
        pins.forEach(PinView::refreshColor);
        refreshSpecialVisuals();
        refreshSevenSegFromPins();
    }

    private void buildSevenSegVisuals() {
        double w = body.getWidth();
        double h = body.getHeight();
        double x0 = 18;            // left margin
        double y0 = 10;            // top margin
        double dw = w - 36;        // digit width
        double dh = h - 24;        // digit height (taller now)
        double t  = 6.0;           // segment thickness

        java.util.function.BiFunction<Double, Double, Polygon> horiz = (x, y) -> {
            double L = dw - 2*t;
            return new Polygon(
                    x, y,  x+t, y-t, x+L-t, y-t, x+L, y, x+L-t, y+t, x+t, y+t
            );
        };
        java.util.function.BiFunction<Double, Double, Polygon> vert = (x, y) -> {
            double L = dh/2 - t;
            return new Polygon(
                    x, y, x+t, y+t, x+t, y+L-t, x, y+L, x-t, y+L-t, x-t, y+t
            );
        };

        Polygon A = horiz.apply(x0 + t,      y0);
        Polygon B = vert .apply(x0 + dw - t, y0 + t);
        Polygon C = vert .apply(x0 + dw - t, y0 + dh/2 + t);
        Polygon D = horiz.apply(x0 + t,      y0 + dh);
        Polygon E = vert .apply(x0,          y0 + dh/2 + t);
        Polygon F = vert .apply(x0,          y0 + t);
        Polygon G = horiz.apply(x0 + t,      y0 + dh/2);

        segPolys.addAll(List.of(A,B,C,D,E,F,G));
        for (Polygon p : segPolys) {
            p.setFill(Color.web("#1d1d1d"));
            p.setStroke(Color.web("#0b0b0b"));
            p.setStrokeWidth(1);
        }

        signBar = new Line(x0 - 12, y0 + dh/2, x0 - 4, y0 + dh/2);
        signBar.setStroke(Color.web("#0b0b0b"));
        signBar.setStrokeWidth(3);

        getChildren().addAll(segPolys);
        getChildren().add(signBar);

    }

    private void refreshSevenSegFromPins() {
        if (!(node instanceof SevenSegDisplay)) return;

        // Read pin states by label
        java.util.Map<String, Integer> bit = new java.util.HashMap<>();
        for (PinView pv : pins) {
            if (pv.isInput()) {
                String lab = pv.getPin().label();
                bit.put(lab, (pv.getPin().signal().value() & 1));
            }
        }
        // Order expected: A,B,C,D,E,F,G
        int a = bit.getOrDefault("A",0);
        int b = bit.getOrDefault("B",0);
        int c = bit.getOrDefault("C",0);
        int d = bit.getOrDefault("D",0);
        int e = bit.getOrDefault("E",0);
        int f = bit.getOrDefault("F",0);
        int g = bit.getOrDefault("G",0);
        int s = bit.getOrDefault("SIGN",0);

        // Colors
        Color on  = Color.web("#ffd54a");   // warm yellow
        Color off = Color.web("#1d1d1d");

        // segPolys: [A,B,C,D,E,F,G] in that order
        if (segPolys.size()==7) {
            segPolys.get(0).setFill(a==1 ? on : off);
            segPolys.get(1).setFill(b==1 ? on : off);
            segPolys.get(2).setFill(c==1 ? on : off);
            segPolys.get(3).setFill(d==1 ? on : off);
            segPolys.get(4).setFill(e==1 ? on : off);
            segPolys.get(5).setFill(f==1 ? on : off);
            segPolys.get(6).setFill(g==1 ? on : off);
        }
        if (signBar != null) {
            signBar.setStroke(s==1 ? on : Color.web("#0b0b0b"));
        }
    }
}
