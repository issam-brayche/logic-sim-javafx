package com.issbr.logsim.ui;

import com.issbr.logsim.core.*;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Line;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;

import java.util.*;

public final class CanvasPane extends Pane {
    private Board board;
    private final Group wireLayer = new Group();
    private final Group gateLayer = new Group();
    private final Group ghostLayer = new Group(); // <-- preview on top of wires, under gates
    private final WireRouter router = new WireRouter(32);   // coarser grid = smoother
    private final Map<Node, GateView> gateViews = new HashMap<>();
    private final Map<Wire, WireView> wireViews = new LinkedHashMap<>();

    private final WiringController wiring = new WiringController(this);

    // Manual mode state
    private boolean manualMode = false;
    private final List<Point2D> manualBends = new ArrayList<>();
    private boolean shiftLock = false;  // Shift forces pure H or V segment
    private Line ghostSegment;          // the moving end segment

    private final Map<Node, StringProperty> names = new HashMap<>();

    public CanvasPane(Board board) {
        this.board = board;
        setStyle("-fx-background-color: #f5f6f8;");
        getChildren().addAll(wireLayer, ghostLayer, gateLayer);

        // keyboard modifiers
        setOnKeyPressed(e -> { if (e.getCode()== KeyCode.SHIFT) shiftLock = true; });
        setOnKeyReleased(e -> { if (e.getCode()== KeyCode.SHIFT) shiftLock = false; });

        addEventFilter(MouseEvent.MOUSE_MOVED, e -> {
            if (manualMode && wiring.isPending()) updateGhostTo(new Point2D(e.getX(), e.getY()));
        });
        addEventFilter(MouseEvent.MOUSE_CLICKED, e -> {
            if (manualMode && wiring.isPending() && wiring.getHoverPin()==null) {
                placeManualBend(new Point2D(e.getX(), e.getY()));
                e.consume();
            }
        });

        setFocusTraversable(true);
    }

    private String makeDefaultName(Node node) {
        String base = switch (node.name()) {
            case "AND" -> "AND";
            case "NAND" -> "NAND";
            case "OR"  -> "OR";
            case "NOR"  -> "NOR";
            case "XOR" -> "XOR";
            case "OR3" -> "OR3";
            case "OR4" -> "OR4";
            case "NOT" -> "NOT";
            case "SW"  -> "SW";
            case "LAMP"-> "LAMP";
            case "7SEG"-> "7SEG";
            default    -> node.name();
        };
        return base + "-" + UUID.randomUUID().toString().substring(0, 4);
    }

    /* public API */
    public void setManualWiring(boolean manual) {
        this.manualMode = manual;
        clearGhost();
    }

    public boolean isManualWiring() { return manualMode; }

    /* ---- coordinates helpers ---- */
    Point2D layerPointForPin(PinView pv) { return wireLayer.sceneToLocal(pv.localToScene(0,0)); }


    public void addGate(Node node) {
        board.addNode(node);
        attachGateView(node);
    }

    private void attachGateView(Node node) {
        var gv = new GateView(node, this::refreshColors);
        gv.setLayoutX(140 + 40*gateViews.size());
        gv.setLayoutY(120 + 30*gateViews.size());

        // naming
        var nameProp = new SimpleStringProperty(makeDefaultName(node));
        names.put(node, nameProp);
        gv.bindName(nameProp);

        // context menu: delete gate
        ContextMenu cm = new ContextMenu();
        MenuItem del = new MenuItem("Delete Gate");
        del.setOnAction(e -> removeNode(node));
        cm.getItems().addAll(del);
        gv.setOnContextMenuRequested(e -> cm.show(gv, e.getScreenX(), e.getScreenY()));


        gateLayer.getChildren().add(gv);
        gateViews.put(node, gv);

        // NEW: put it at the center of the visible area
        centerGate(gv);

        gv.layoutXProperty().addListener((o,a,b) -> rerouteFor(node));
        gv.layoutYProperty().addListener((o,a,b) -> rerouteFor(node));

        gv.getAllPins().forEach(pv -> pv.setOnMouseEntered(e -> wiring.setHoverPin(pv)));
        gv.getAllPins().forEach(pv -> pv.setOnMouseExited (e -> wiring.setHoverPin(null)));
        gv.getAllPins().forEach(pv -> pv.setOnMouseClicked(e -> wiring.onPinClicked(pv)));
    }

    void removeNode(Node node) {
        // remove wires (views + model)
        var toRemove = new ArrayList<Wire>();
        wireViews.forEach((w, wv) -> {
            if (w.from().owner()==node || w.to().owner()==node) toRemove.add(w);
        });
        toRemove.forEach(this::removeWire);

        // remove gate view
        var gv = gateViews.remove(node);
        if (gv != null) gateLayer.getChildren().remove(gv);

        names.remove(node);
        board.removeNode(node);

        rebuildObstacles();  // keep router state consistent
    }

    void removeWire(Wire w) {
        var wv = wireViews.remove(w);
        if (wv != null) wireLayer.getChildren().remove(wv.getNode());
        board.removeWire(w);
    }

    void connectPins(PinView from, PinView to) {
        Wire w = board.connect(from.getPin(), to.getPin());
        var wv = new WireView(from, to, router, wireLayer, () -> removeWire(w));
        wireViews.put(w, wv);
        wireLayer.getChildren().add(wv.getNode());

        if (manualMode && manualBends.size() >= 2) {
            // Use the user-drawn path (layer coords already)
            wv.setManualPath(List.copyOf(manualBends));
        } else {
            rebuildObstacles();
            wv.rebuildPathNow();              // fallback to auto 2/3-segment
        }
        clearGhost();
    }

    void rerouteFor(Node moved) {
        rebuildObstacles();
        wireViews.entrySet().stream()
                .filter(e -> e.getKey().from().owner()==moved || e.getKey().to().owner()==moved)
                .forEach(e -> e.getValue().rebuildPathNow());
    }

    public void refreshColors() {
        wireViews.values().forEach(WireView::refreshColor);
        gateViews.values().forEach(GateView::refreshPinColors);
    }

    private void rebuildObstacles() {
        var boxes = new ArrayList<Rectangle2D>();
        gateViews.values().forEach(gv -> {
            Bounds b = wireLayer.sceneToLocal(gv.localToScene(gv.getBodyBounds()));
            boxes.add(new Rectangle2D(b.getMinX(), b.getMinY(), b.getWidth(), b.getHeight()));
        });
        router.setObstacles(boxes, 12);
    }

    /* ---------- Manual-mode helpers ---------- */

    /** Called by WiringController when first pin is chosen in manual mode. */
    /* ---- manual mode lifecycle ---- */
    void startManualPath(Point2D startAnchorInLayer) {
        manualBends.clear();
        ghostLayer.getChildren().clear();
        ghostSegment = new Line(startAnchorInLayer.getX(), startAnchorInLayer.getY(),
                startAnchorInLayer.getX(), startAnchorInLayer.getY());
        ghostSegment.setStroke(Color.web("#7aa2f7"));
        ghostSegment.setStrokeWidth(2.5);
        ghostSegment.getStrokeDashArray().setAll(8.0, 6.0);
        ghostLayer.getChildren().add(ghostSegment);
    }

    private void placeManualBend(Point2D canvasPoint) {
        // project the point orthogonally from the last anchor (which is either the start anchor or the last bend)
        Point2D anchor = currentAnchor();
        Point2D cur = router.snapToGrid(canvasToLayer(canvasPoint));
        cur = projectOrthogonal(anchor, cur);
        if (!cur.equals(anchor)) {
            manualBends.add(cur); // store bend
            // advance ghost’s start to this bend
            ghostSegment.setStartX(cur.getX());
            ghostSegment.setStartY(cur.getY());
        }
    }

    private Point2D projectOrthogonal(Point2D anchor, Point2D target) {
        if (shiftLock) {
            // lock to dominant axis of mouse movement
            if (Math.abs(target.getX()-anchor.getX()) > Math.abs(target.getY()-anchor.getY()))
                return new Point2D(target.getX(), anchor.getY());
            else
                return new Point2D(anchor.getX(), target.getY());
        } else {
            // choose the closest orthogonal projection
            double dx = Math.abs(target.getX()-anchor.getX());
            double dy = Math.abs(target.getY()-anchor.getY());
            return (dx < dy) ? new Point2D(anchor.getX(), target.getY())
                    : new Point2D(target.getX(), anchor.getY());
        }
    }

    private Point2D currentAnchor() {
        if (manualBends.isEmpty()) {
            // start anchor is the pending pin center
            return layerPointForPin(wiring.getPending());
        } else {
            return manualBends.get(manualBends.size()-1);
        }
    }


    private void updateGhostTo(Point2D canvasPoint) {
        if (ghostSegment == null) return;
        Point2D anchor = currentAnchor();

        // If hovering an end pin, snap ghost end exactly to that pin center
        PinView hp = wiring.getHoverPin();
        Point2D end = (hp != null) ? layerPointForPin(hp)
                : projectOrthogonal(anchor, router.snapToGrid(canvasToLayer(canvasPoint)));

        ghostSegment.setStartX(anchor.getX());
        ghostSegment.setStartY(anchor.getY());
        ghostSegment.setEndX(end.getX());
        ghostSegment.setEndY(end.getY());
    }

    void clearGhost() {
        manualBends.clear();
        ghostLayer.getChildren().clear();
        ghostSegment = null;
    }

    Point2D canvasToLayer(Point2D p) {
        return wireLayer.sceneToLocal(this.localToScene(p));
    }

    /* used by WiringController to query mode */
    boolean isManualMode() { return manualMode; }

    /* ---- connection creation ---- */
    void finishConnection(PinView from, PinView to) {
        Wire w = board.connect(from.getPin(), to.getPin());
        var wv = new WireView(from, to, router, wireLayer, () -> removeWire(w));
        wireViews.put(w, wv);
        wireLayer.getChildren().add(wv.getNode());

        if (manualMode) {
            // build path = [startAnchor] + bends + [endAnchor] (no snapping on endpoints)
            Point2D start = layerPointForPin(from);
            Point2D end   = layerPointForPin(to);
            List<Point2D> path = new ArrayList<>(2 + manualBends.size());
            path.add(start);
            path.addAll(manualBends);
            // ensure last segment reaches the end orthogonally
            if (!manualBends.isEmpty()) {
                Point2D last = manualBends.get(manualBends.size()-1);
                // if last bend not aligned with end, project one more point
                if (last.getX()!=end.getX() && last.getY()!=end.getY()) {
                    // choose the shorter extra jog
                    Point2D extra = (Math.abs(end.getX()-last.getX()) < Math.abs(end.getY()-last.getY()))
                            ? new Point2D(end.getX(), last.getY())
                            : new Point2D(last.getX(), end.getY());
                    path.add(extra);
                }
            } else {
                // no bends: add one orthogonal turn near the end
                Point2D extra = (Math.abs(end.getX()-start.getX()) < Math.abs(end.getY()-start.getY()))
                        ? new Point2D(start.getX(), end.getY())
                        : new Point2D(end.getX(), start.getY());
                path.add(extra);
            }
            path.add(end);

            wv.setManualPath(path);
        } else {
            rebuildObstacles();
            wv.rebuildPathNow(); // auto dogleg heuristic
        }
        clearGhost();
    }

    private PinView findPinView(Pin p) {
        GateView gv = gateViews.get(p.owner());
        if (gv == null) return null;
        for (PinView pv : gv.getAllPins()) if (pv.getPin()==p) return pv;
        return null;
    }

    public void loadModel(Board newBoard,
                          Map<Node,double[]> layout,
                          Map<Node,String> optionalNames) {
        // 0) wipe views/state (do NOT touch newBoard)
        getChildren().clear();
        wireLayer.getChildren().clear();
        gateLayer.getChildren().clear();
        ghostLayer.getChildren().clear();
        gateViews.clear();
        wireViews.clear();
        names.clear();

        // 1) swap model
        this.board = newBoard;

        // 2) re-add layers
        getChildren().addAll(wireLayer, ghostLayer, gateLayer);

        // 3) SNAPSHOTS of nodes/wires to avoid CME
        var nodesSnapshot = new ArrayList<>(newBoard.nodes());
        var wiresSnapshot = new ArrayList<>(newBoard.wires());

        // 4) build gate views (no model mutation!)
        for (Node n : nodesSnapshot) {
            attachGateView(n);// view only
            var gv = gateViews.get(n);

            // restore position
            double[] xy = layout != null ? layout.get(n) : null;
            if (xy != null) { gv.setLayoutX(xy[0]); gv.setLayoutY(xy[1]); }

            // restore name if provided
            if (optionalNames != null && optionalNames.get(n) != null) {
                names.get(n).set(optionalNames.get(n));
            }
        }

        // 5) rebuild wire views (no model mutation!)
        for (Wire w : wiresSnapshot) {
            PinView pvFrom = findPinView(w.from());
            PinView pvTo   = findPinView(w.to());
            if (pvFrom == null || pvTo == null) continue;

            var wv = new WireView(pvFrom, pvTo, router, wireLayer, () -> removeWire(w));
            wireViews.put(w, wv);
            wireLayer.getChildren().add(wv.getNode());
        }

        // 6) rebuild obstacles & route all once
        rebuildObstacles();
        wireViews.values().forEach(WireView::rebuildPathNow);

        // 7) refresh colors
        refreshColors();
    }

    // Compute the current visible center (in gateLayer's local coordinates)
    private javafx.geometry.Point2D centerInLayer() {
        // Center of the *CanvasPane* as seen on screen
        var paneCenterInScene = this.localToScene(getWidth() / 2.0, getHeight() / 2.0);
        // Convert that point to the gateLayer's local coordinates
        return gateLayer.sceneToLocal(paneCenterInScene);
    }

    // Place a GateView so its rectangle body is centered on the visible center
    private void centerGate(GateView gv) {
        var c = centerInLayer();
        var b = gv.getBodyBounds();                  // (0,0)-(w,h) in GV local coords
        double w = b.getWidth(), h = b.getHeight();
        gv.setLayoutX(c.getX() - w / 2.0);
        gv.setLayoutY(c.getY() - h / 2.0);
    }

    public java.util.Map<Node, GateView> gateViews() { return java.util.Collections.unmodifiableMap(gateViews); }
    public String getName(Node n) { return names.get(n).get(); }
}
