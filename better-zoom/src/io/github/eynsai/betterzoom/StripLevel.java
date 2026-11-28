package io.github.eynsai.betterzoom;

import bitwig.obf.aYO; // the mixer panel, which runs the strip width zoom
import bitwig.obf.bvV; // a mixer strip
import bitwig.obf.bzE; // the mixer's strip list
import bitwig.obf.dXk; // a strip's width-adjustable cell
import bitwig.obf.dnf; // the pointer source a widget answers pointer queries through
import bitwig.obf.dve; // a widget
import bitwig.obf.enQ; // widget geometry: hit tests and position conversions
import com.bitwig.base.geom.DoublePoint;

import java.util.ArrayList;
import java.util.List;

// One remembered strip width that every strip is set to on each width zoom, so all strips end up level
final class StripLevel {

    // All on Bitwig's UI thread: the level, the zoom in progress, and the cells it set
    private static long level;
    private static boolean levelSet;
    private static boolean zooming;
    private static long requested;
    private static List<dXk> zoomedCells;
    private static bzE laidOutList;
    private static double exactLevel;

    // A width zoom begins: settle any pending level, and with no level yet, seed it from the strip under the pointer
    static void begin(aYO panel) {
        settle();
        zooming = true;
        if (levelSet)
            return;
        dnf source = panel.kK_();
        DoublePoint point = source == null ? null : source.Hnt(panel); // the pointer over the panel
        if (point == null)
            return;
        double y = Math.min(Math.max(point.MRY(), 0.0), panel.yiX() - 1.0); // pointer y, panel height
        Object hit = enQ.cfM(panel, point.cfM(), y, bvV.class); // the deepest strip at the point
        if (!(hit instanceof bvV strip) || !(strip.IwV instanceof dXk cell)) // the strip's cell
            return;
        long stored = cell.pvS(); // the cell's stored width
        if (stored < 0)
            return;
        level = stored;
        levelSet = true;
    }

    static void end() {
        zooming = false;
    }

    // A strip step's starting width: the level during a zoom that has one, else the strip's own
    static long levelOf(long stored) {
        return zooming && levelSet ? level : stored;
    }

    // A strip step's result: during a zoom, collect the cell and its requested width, then set it
    static void setWidth(dXk cell, long width) {
        if (zooming && width > 0) {
            requested = width;
            if (zoomedCells == null)
                zoomedCells = new ArrayList<>();
            zoomedCells.add(cell);
        }
        cell.nVd(width); // the cell's width setter
    }

    // After the list lays out, the zoomed cells hold Bitwig's clamps of the requested width
    static void afterLayout(bzE list) {
        laidOutList = list;
        settle();
    }

    // The level is the requested width while any cell follows it, else the nearest end of the widths they reached
    private static void settle() {
        List<dXk> cells = zoomedCells;
        if (cells == null)
            return;
        zoomedCells = null;
        long lowest = Long.MAX_VALUE, highest = Long.MIN_VALUE;
        for (dXk cell : cells) {
            long width = cell.TtY(cell.FzB); // the stored pixel width, in UI units
            if (width <= 0)
                continue;
            lowest = Math.min(lowest, width);
            highest = Math.max(highest, width);
        }
        if (lowest > highest)
            return;
        level = Math.max(lowest, Math.min(highest, requested));
        levelSet = true;
    }

    // Whether a widget lies inside the panel of the strip list last laid out
    static boolean isWheelTarget(dve widget) {
        bzE list = laidOutList;
        if (list == null)
            return false;
        dve panel = list.ifN(); // the mixer panel holding the list
        for (dve ancestor = widget; ancestor != null; ancestor = ancestor.RbC()) // climbing through parents
            if (ancestor == panel)
                return true;
        return false;
    }

    // Smooth zoom pixels scale the level along Bitwig's zoom curve, positive ones zooming out
    static void zoomBy(int pixels) {
        bzE list = laidOutList;
        if (list == null)
            return;
        settle();

        // The exact level carries fractions between events, leading the stored level by up to the lead
        if (levelSet) {
            if (Math.abs(exactLevel - level) > LevelZoomAxis.MAX_LEAD)
                exactLevel = level;
            exactLevel *= Math.pow(2.0, -pixels / LevelZoomAxis.ZOOM_PIXELS_PER_DOUBLING);
            long next = Math.round(exactLevel);
            if (next == level || next == requested)
                return;
            level = next;
        }

        // Every strip goes to the level through the panel's width zoom, stepping by nothing
        list.ifN().cfM(0, false); // the panel's width zoom, by a step of nothing
    }
}
