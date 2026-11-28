package io.github.eynsai.betterzoom;

import bitwig.obf.bAO; // the filler below the arranger's last track
import bitwig.obf.btO; // the arranger's track lane list
import bitwig.obf.dTA; // a scroll viewport
import bitwig.obf.dXk; // a track row's height-adjustable cell
import bitwig.obf.dnf; // the pointer source a widget answers pointer queries through
import bitwig.obf.dve; // a widget
import bitwig.obf.enQ; // widget geometry: hit tests and position conversions
import com.bitwig.base.geom.DoublePoint;

import java.util.Map;
import java.util.WeakHashMap;

// A lane list layout keeps the track under the pointer at the same height on screen
final class LaneAnchor {

    // What one list's layout captured: the track, where the pointer was on it, and where in the viewport
    private static final class Capture {
        dve widget;
        double point;
        double fraction;
        double offset;
        boolean anchored;
    }

    // One capture per list; widgets have identity equality
    private static final Map<btO, Capture> CAPTURES = new WeakHashMap<>();

    // Before a layout: the track or filler under the pointer, unless a drag is in progress
    static void capture(btO list) {
        Capture capture = CAPTURES.computeIfAbsent(list, newList -> new Capture());
        capture.widget = null;
        capture.anchored = false;
        dnf source = list.kK_();
        if (source == null || source.eLY() != null) // the pointer source, and its active drag
            return;
        DoublePoint pointer = source.Hnt(list); // the pointer over the list
        if (pointer == null)
            return;

        // The laid-out track, or else the filler, at the pointer's height, and the pointer's fraction along it
        double x = Math.min(Math.max(pointer.cfM(), 0.0), list.Sxo() - 1.0); // pointer x, list width
        dve widget = (dve) enQ.cfM(list, x, pointer.MRY(), dXk.class); // the deepest cell at the point
        if (widget == null)
            widget = (dve) enQ.cfM(list, x, pointer.MRY(), bAO.class);
        if (widget == null || widget.yiX() <= 0) // its height
            return;
        double top = enQ.MRY(widget, 0L, list); // the widget's top, in list coordinates

        // How far into the enclosing viewport the pointer is, which must be within it
        dve viewport = list.RbC(); // climbing through parents
        while (viewport != null && !(viewport instanceof dTA))
            viewport = viewport.RbC();
        if (viewport == null)
            return;
        double offset = pointer.MRY() - enQ.MRY(viewport, 0L, list);
        if (offset < 0 || offset >= viewport.yiX())
            return;
        capture.point = pointer.MRY();
        capture.fraction = (pointer.MRY() - top) / widget.yiX();
        capture.offset = offset;
        capture.widget = widget;
        capture.anchored = true;
    }

    // After a layout: if the track is still in the list, scroll by however far its anchored point moved
    static void restore(btO list) {
        Capture capture = CAPTURES.get(list);
        if (capture == null || capture.widget == null)
            return;
        dve widget = capture.widget;
        capture.widget = null;
        dve ancestor = widget;
        while (ancestor != null && ancestor != list)
            ancestor = ancestor.RbC();
        if (ancestor == null)
            return;

        // Below half a pixel of movement there is nothing to correct
        double moved = enQ.MRY(widget, 0L, list) + capture.fraction * widget.yiX();
        if (Math.abs(moved - capture.point) < 0.5)
            return;
        list.cfM(0L, Math.round(moved - capture.offset), list.Sxo(), 1L, 0f, 0f, false); // scroll a rectangle into view
    }

    // Whether the list's last layout kept the pointer's track in place, so its zoom must not scroll as well
    static boolean anchored(btO list) {
        Capture capture = CAPTURES.get(list);
        return capture != null && capture.anchored;
    }

    static void forget(btO list) {
        Capture capture = CAPTURES.get(list);
        if (capture != null)
            capture.anchored = false;
    }
}
