package com.issbr.logsim.ui;

import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;

import java.util.ArrayList;
import java.util.List;

public final class WireRouter {
    private final double grid;                 // e.g., 24 or 32 for speed
    private List<Rectangle2D> obstacles = List.of();
    private double margin = 12;                // clearance around nodes

    public WireRouter(double grid) { this.grid = grid; }

    public void setObstacles(List<Rectangle2D> raw, double margin) {
        this.margin = margin;
        // inflate to keep distance from nodes
        List<Rectangle2D> out = new ArrayList<>(raw.size());
        for (Rectangle2D r : raw) {
            out.add(new Rectangle2D(
                    r.getMinX()-margin, r.getMinY()-margin,
                    r.getWidth()+2*margin, r.getHeight()+2*margin
            ));
        }
        this.obstacles = out;
    }

    private Point2D snap(Point2D p){
        return new Point2D(Math.round(p.getX()/grid)*grid, Math.round(p.getY()/grid)*grid);
    }

    /** Fast overlap check: does the axis-aligned segment AB intersect any box? */
    private boolean segBlocked(Point2D a, Point2D b) {
        double x1 = Math.min(a.getX(), b.getX()), x2 = Math.max(a.getX(), b.getX());
        double y1 = Math.min(a.getY(), b.getY()), y2 = Math.max(a.getY(), b.getY());
        boolean horiz = Math.abs(a.getY()-b.getY()) < 0.5;
        for (Rectangle2D r : obstacles) {
            if (horiz) {
                if (y1 >= r.getMinY() && y1 <= r.getMaxY() &&
                        x2 >= r.getMinX() && x1 <= r.getMaxX()) return true;
            } else { // vertical
                if (x1 >= r.getMinX() && x1 <= r.getMaxX() &&
                        y2 >= r.getMinY() && y1 <= r.getMaxY()) return true;
            }
        }
        return false;
    }

    /** Try straight, then 1-bend (HV/VH). If blocked, nudge the bend line outward a few steps. */
    public List<Point2D> route(Point2D start, Point2D end) {
        Point2D s = snap(start), t = snap(end);
        List<Point2D> path = new ArrayList<>(4);

        // 0) straight if possible
        if (Math.abs(s.getX()-t.getX()) < 0.5 && !segBlocked(s, t)) {
            path.add(s); path.add(t); return path;
        }
        if (Math.abs(s.getY()-t.getY()) < 0.5 && !segBlocked(s, t)) {
            path.add(s); path.add(t); return path;
        }

        // 1) simple doglegs (HV then VH)
        Point2D hv1 = new Point2D(t.getX(), s.getY());
        if (!segBlocked(s, hv1) && !segBlocked(hv1, t)) {
            path.add(s); path.add(hv1); path.add(t); return path;
        }
        Point2D vh1 = new Point2D(s.getX(), t.getY());
        if (!segBlocked(s, vh1) && !segBlocked(vh1, t)) {
            path.add(s); path.add(vh1); path.add(t); return path;
        }

        // 2) nudged doglegs: sweep outwards a few grid steps (fast O(k*N))
        final int MAX_STEPS = 20; // small and fast
        // Sweep vertical bend lines near t.x and s.x
        for (int k=1; k<=MAX_STEPS; k++) {
            double dx = k*grid;
            for (double xTry : new double[]{ t.getX()+dx, t.getX()-dx, s.getX()+dx, s.getX()-dx }) {
                Point2D p1 = new Point2D(xTry, s.getY());
                Point2D p2 = new Point2D(xTry, t.getY());
                if (!segBlocked(s, p1) && !segBlocked(p1, p2) && !segBlocked(p2, t)) {
                    path.add(s); path.add(p1); path.add(p2); path.add(t); return path;
                }
            }
        }
        // Sweep horizontal bend lines near t.y and s.y
        for (int k=1; k<=MAX_STEPS; k++) {
            double dy = k*grid;
            for (double yTry : new double[]{ t.getY()+dy, t.getY()-dy, s.getY()+dy, s.getY()-dy }) {
                Point2D p1 = new Point2D(s.getX(), yTry);
                Point2D p2 = new Point2D(t.getX(), yTry);
                if (!segBlocked(s, p1) && !segBlocked(p1, p2) && !segBlocked(p2, t)) {
                    path.add(s); path.add(p1); path.add(p2); path.add(t); return path;
                }
            }
        }

        // 3) worst case fallback: mid-X dogleg (may cross boxes, but won't hang UI)
        Point2D mid = new Point2D((s.getX()+t.getX())/2.0, s.getY());
        path.add(s); path.add(mid); path.add(new Point2D(mid.getX(), t.getY())); path.add(t);
        return path;
    }

    public javafx.geometry.Point2D snapToGrid(javafx.geometry.Point2D p){
        return new javafx.geometry.Point2D(
                Math.round(p.getX()/grid)*grid,
                Math.round(p.getY()/grid)*grid
        );
    }
}
