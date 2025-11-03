package com.issbr.logsim.ui;

import javafx.beans.InvalidationListener;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.scene.shape.Line;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;

import java.util.ArrayList;
import java.util.List;

public final class WireView {
    private final PinView from, to;
    private final WireRouter router;
    private final Node layer;             // <-- the node we draw into (wireLayer)
    private final Group group = new Group();

    private List<Point2D> path = List.of();
    private boolean dirty = true;

    private List<Point2D> manualPath = null; // optional full path (will have endpoints overridden)

    private final Runnable onDelete;


    public WireView(PinView from, PinView to, WireRouter router, Node layer, Runnable onDelete) {
        this.from = from; this.to = to; this.router = router; this.layer = layer; this.onDelete = onDelete;

        // mark dirty on any endpoint movement/transform
        InvalidationListener l = o -> dirty = true;
        from.layoutXProperty().addListener(l);  from.layoutYProperty().addListener(l);
        to.layoutXProperty().addListener(l);    to.layoutYProperty().addListener(l);
        from.localToSceneTransformProperty().addListener(l);
        to.localToSceneTransformProperty().addListener(l);

        rebuildPathNow();
        refreshColor();
    }

    public Group getNode() { return group; }

    /** force rebuild (caller should reset router reservations first if doing a batch) */
    public void rebuildPathNow() {
        if (manualPath != null) {  // manual: just redraw with live endpoints
            redraw();
            dirty = false;
            return;
        }
        // auto route
        Point2D a = anchorInLayer(from);
        Point2D b = anchorInLayer(to);
        path = router.route(a, b);
        redraw();
        dirty = false;
    }
    public void rebuildPathIfNeeded() { if (dirty) rebuildPathNow(); }

    public void invalidateIfEndpointsMoved() { dirty = true; }

    public void refreshColor() {
        boolean high = ((from.getPin().signal().value() & 1) == 1);
        Color c = high ? Color.web("#ff5b6b") : Color.web("#555");
        group.getChildren().forEach(n -> { if (n instanceof Line ln) ln.setStroke(c); });
    }

    private void redraw() {
        group.getChildren().clear();

        java.util.List<Point2D> pts = (manualPath != null && manualPath.size() >= 2)
                ? new java.util.ArrayList<>(manualPath)
                : path;

        if (manualPath != null && manualPath.size() >= 2) {
            pts.set(0, anchorInLayer(from));
            pts.set(pts.size()-1, anchorInLayer(to));
        }

        ContextMenu cm = new ContextMenu();
        MenuItem del = new MenuItem("Delete Wire");
        del.setOnAction(e -> { if (onDelete != null) onDelete.run(); });
        cm.getItems().add(del);

        for (int i=0;i<pts.size()-1;i++) {
            Point2D p = pts.get(i), q = pts.get(i+1);
            Line ln = new Line(p.getX(), p.getY(), q.getX(), q.getY());
            ln.setStrokeWidth(3);
            ln.setStroke(((from.getPin().signal().value() & 1)==1) ? Color.web("#ff5b6b") : Color.web("#555"));
            ln.setOnContextMenuRequested(e -> cm.show(ln, e.getScreenX(), e.getScreenY()));
            group.getChildren().add(ln);
        }
    }

    /** center of the pin circle in the wireLayer's local coordinates */
    private Point2D anchorInLayer(PinView pv) {
        // For Circle, (0,0) is the center in local coordinates.
        return layer.sceneToLocal(pv.localToScene(0, 0));
    }

    public void setManualPath(java.util.List<javafx.geometry.Point2D> pointsInLayer) {
        this.manualPath = new ArrayList<>(pointsInLayer);
        redraw();
        refreshColor();
    }
}