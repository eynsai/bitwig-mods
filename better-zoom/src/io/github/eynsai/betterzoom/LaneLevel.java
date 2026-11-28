package io.github.eynsai.betterzoom;

import bitwig.obf.btO; // the arranger's track lane list
import bitwig.obf.btu; // a group track's row, whose height follows the level but never sets it
import bitwig.obf.dXk; // a track row's height-adjustable cell
import bitwig.obf.dnf; // the pointer source a widget answers pointer queries through
import bitwig.obf.dve; // a widget
import bitwig.obf.enQ; // widget geometry: hit tests and position conversions
import com.bitwig.base.geom.DoublePoint;

import java.util.ArrayList;
import java.util.List;

// One remembered lane height that every track is set to on each lane zoom, so all tracks end up level
final class LaneLevel {

    // All on Bitwig's UI thread: the level, the zoom in progress, and the cells it set
    private static long level;
    private static boolean levelSet;
    private static boolean zooming;
    private static long requested;
    private static List<dXk> zoomedCells;
    private static btO laidOutList;
    private static double exactLevel;

    // A lane zoom begins: settle any pending level, and with no level yet, seed it from the track under the pointer
    static void begin(btO list) {
        settle();
        zooming = true;
        if (levelSet)
            return;
        dve hit = pointerHit(list, dXk.class);
        if (!(hit instanceof dXk cell) || insideGroupRow(cell, list))
            return;
        long stored = cell.ASH(); // the cell's stored height
        if (stored < 0)
            return;
        level = stored;
        levelSet = true;
    }

    static void end() {
        zooming = false;
    }

    // A row step's starting height: the level during a zoom that has one, else the row's own
    static long levelOf(long stored) {
        return zooming && levelSet ? level : stored;
    }

    // A row step's result: during a zoom, collect the cell and its requested height, then set it
    static void setHeight(dXk cell, long height) {
        if (zooming && height > 0) {
            requested = height;
            if (zoomedCells == null)
                zoomedCells = new ArrayList<>();
            zoomedCells.add(cell);
        }
        cell.IwV(height); // the cell's height setter
    }

    // After the list lays out, the zoomed cells hold Bitwig's clamps of the requested height
    static void afterLayout(btO list) {
        laidOutList = list;
        settle();
    }

    // The level is the requested height while any cell follows it, else the nearest end of the heights they reached
    private static void settle() {
        List<dXk> cells = zoomedCells;
        if (cells == null)
            return;
        zoomedCells = null;
        long lowest = Long.MAX_VALUE, highest = Long.MIN_VALUE;
        for (dXk cell : cells) {
            long height = cell.TtY(cell.UNj); // the stored pixel height, in UI units
            if (height <= 0)
                continue;
            lowest = Math.min(lowest, height);
            highest = Math.max(highest, height);
        }
        if (lowest > highest)
            return;
        level = Math.max(lowest, Math.min(highest, requested));
        levelSet = true;
    }

    // Whether a widget lies inside the panel of the lane list last laid out
    static boolean isWheelTarget(dve widget) {
        btO list = laidOutList;
        if (list == null)
            return false;
        dve panel = list.ifN(); // the arranger panel holding the list
        for (dve ancestor = widget; ancestor != null; ancestor = ancestor.RbC()) // climbing through parents
            if (ancestor == panel)
                return true;
        return false;
    }

    // Smooth zoom pixels scale the level along Bitwig's zoom curve, positive ones zooming out
    static void zoomBy(int pixels) {
        btO list = laidOutList;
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

        // Every track goes to the level through the all-lanes zoom, stepping by nothing
        list.cfM(0, false, List.of()); // zoom all lanes: step, selected only, selection
    }

    // The widget of a class under the pointer over the list, its horizontal position kept within the list
    private static dve pointerHit(btO list, Class<?> widgetClass) {
        dnf source = list.kK_();
        DoublePoint point = source == null ? null : source.Hnt(list); // the pointer over the list
        if (point == null)
            return null;
        double x = Math.min(Math.max(point.cfM(), 0.0), list.Sxo() - 1.0); // pointer x, list width
        return (dve) enQ.cfM(list, x, point.MRY(), widgetClass); // the deepest such widget at the point
    }

    private static boolean insideGroupRow(dve widget, btO list) {
        for (dve ancestor = widget; ancestor != null && ancestor != list; ancestor = ancestor.RbC())
            if (ancestor instanceof btu)
                return true;
        return false;
    }
}
