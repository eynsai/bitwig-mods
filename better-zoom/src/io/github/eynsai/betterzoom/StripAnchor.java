package io.github.eynsai.betterzoom;

import bitwig.obf.bAO; // the filler after the last track
import bitwig.obf.bvV; // a mixer strip
import bitwig.obf.bzE; // the mixer's strip list
import bitwig.obf.dTA; // a scroll viewport
import bitwig.obf.dnf; // the pointer source a widget answers pointer queries through
import bitwig.obf.dve; // a widget
import bitwig.obf.enQ; // widget geometry: hit tests and position conversions
import com.bitwig.base.geom.DoublePoint;

import java.util.Map;
import java.util.WeakHashMap;

// A layout of the mixer's strip viewport keeps the strip under the pointer at the same place on screen
final class StripAnchor {

    // Bitwig's scroll-into-view leaves an axis where it is when given this alignment
    private static final float KEEP_AXIS = -2f;

    // What one viewport's layout captured: the strip, where the pointer was on it, and where in the viewport
    private static final class Capture {
        dve widget;
        double point;
        double fraction;
        double offset;
    }

    // One capture per viewport; widgets have identity equality
    private static final Map<dTA, Capture> CAPTURES = new WeakHashMap<>();

    // Before a layout of the strip list's own viewport: the strip or filler under the pointer, unless dragging
    static void capture(dTA viewport) {
        Capture existing = CAPTURES.get(viewport);
        if (existing != null)
            existing.widget = null;
        if (!isStripListViewport(viewport))
            return;
        dnf source = viewport.kK_();
        if (source == null || source.eLY() != null) // the pointer source, and its active drag
            return;
        DoublePoint pointer = source.Hnt(viewport); // the pointer over the viewport
        if (pointer == null)
            return;

        // The laid-out strip, or else the filler, at the pointer, and the pointer's fraction across it
        double y = Math.min(Math.max(pointer.MRY(), 0.0), viewport.yiX() - 1.0); // pointer y, viewport height
        dve widget = (dve) enQ.cfM(viewport, pointer.cfM(), y, bvV.class); // the deepest strip at the point
        if (widget == null)
            widget = (dve) enQ.cfM(viewport, pointer.cfM(), y, bAO.class);
        if (widget == null || widget.Sxo() <= 0) // its width
            return;
        double offset = pointer.cfM();
        if (offset < 0 || offset >= viewport.Sxo())
            return;

        // Remember it for the restore after this layout
        Capture capture = existing != null ? existing : new Capture();
        capture.point = pointer.cfM();
        capture.fraction = (pointer.cfM() - enQ.cfM(widget, 0L, viewport)) / widget.Sxo(); // its left, in viewport x
        capture.offset = offset;
        capture.widget = widget;
        CAPTURES.put(viewport, capture);
    }

    // A viewport anchors only as the strip list's own: its nearest list or viewport ancestor is an outermost strip list
    private static boolean isStripListViewport(dTA viewport) {
        dve ancestor = viewport.RbC(); // climbing through parents
        while (ancestor != null && !(ancestor instanceof bzE)) {
            if (ancestor instanceof dTA)
                return false;
            ancestor = ancestor.RbC();
        }
        if (ancestor == null)
            return false;
        for (dve above = ancestor.RbC(); above != null; above = above.RbC())
            if (above instanceof bzE)
                return false;
        return true;
    }

    // After a layout: if the strip is still in the viewport, scroll it so its anchored point is back under the pointer
    static void restore(dTA viewport) {
        Capture capture = CAPTURES.get(viewport);
        if (capture == null || capture.widget == null)
            return;
        dve widget = capture.widget;
        capture.widget = null;
        dve ancestor = widget;
        while (ancestor != null && ancestor != viewport)
            ancestor = ancestor.RbC();
        if (ancestor == null)
            return;

        // Below half a pixel of movement there is nothing to correct; the strip scrolls itself into place
        double anchoredX = capture.fraction * widget.Sxo();
        if (Math.abs(enQ.cfM(widget, 0L, viewport) + anchoredX - capture.point) < 0.5)
            return;
        widget.cfM(Math.round(anchoredX - capture.offset), 0L, 1L, 1L, 0f, KEEP_AXIS, false); // scroll into view
    }
}
