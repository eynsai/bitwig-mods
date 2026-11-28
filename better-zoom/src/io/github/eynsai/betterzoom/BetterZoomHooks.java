package io.github.eynsai.betterzoom;

import bitwig.obf.aYO; // the mixer panel, which runs the strip width zoom
import bitwig.obf.bsB; // one kind of arranger row, with a lane zoom step
import bitwig.obf.btO; // the arranger's track lane list
import bitwig.obf.btR; // another kind of arranger row, with a lane zoom step
import bitwig.obf.btu; // a group track's row, with a lane zoom step
import bitwig.obf.bvV; // a mixer strip, with a width zoom step
import bitwig.obf.bzE; // the mixer's strip list
import bitwig.obf.dSX; // a viewport's scroll offset and zoom along one axis
import bitwig.obf.dTA; // a scroll viewport
import bitwig.obf.dTF; // the zoom handler a viewport gives a wheel event
import bitwig.obf.dXk; // a track row's height-adjustable cell, or a strip's width-adjustable cell
import bitwig.obf.dve; // a widget
import bml.api.Arg;
import bml.api.At;
import bml.api.Bml;
import bml.api.Hook;
import bml.api.Return;
import bml.api.This;
import com.bitwig.base.geom.pCj; // an axis: horizontal or vertical

public final class BetterZoomHooks {
    private static final Bml.Mod MOD = Bml.mod("better-zoom");
    private static volatile boolean failureReported;

    // The zoom finder's arguments, for its no-zoomer return
    private record FinderInput(dve widget, boolean vertical) {}
    private static final ThreadLocal<FinderInput> FINDER_INPUT = new ThreadLocal<>();

    // The level a zoom handler is zooming, until it takes its axis
    private static volatile LevelZoomAxis pendingLevelZoom;

    // Before a layout, note what is under the pointer in the lane list or the strip list's viewport
    @Hook(target = dve.class, method = "WLh()V", at = At.ENTRY, id = "before-layout")
    public static void beforeLayout(@This dve widget) {
        try {
            if (widget instanceof btO list)
                LaneAnchor.capture(list);
            if (widget instanceof dTA viewport)
                StripAnchor.capture(viewport);
        } catch (Throwable failure) {
            reportFailure(failure);
        }
    }

    // After a layout, put that back under the pointer, and settle the level the list's last zoom reached
    @Hook(target = dve.class, method = "WLh()V", at = At.BEFORE_RETURN, id = "after-layout")
    public static void afterLayout(@This dve widget) {
        try {
            if (widget instanceof btO list) {
                LaneAnchor.restore(list);
                LaneLevel.afterLayout(list);
            }
            if (widget instanceof dTA viewport)
                StripAnchor.restore(viewport);
            if (widget instanceof bzE list)
                StripLevel.afterLayout(list);
        } catch (Throwable failure) {
            reportFailure(failure);
        }
    }

    // Each lane zoom runs with the shared level, all lanes or the selected ones
    @Hook(target = btO.class, method = "cfM(IZLjava/util/List;)V", at = At.ENTRY, id = "zoom-lanes-begin")
    public static void zoomLanesBegin(@This btO list) {
        beginLaneZoom(list);
    }

    @Hook(target = btO.class, method = "cfM(IZLjava/util/List;)V", at = At.BEFORE_RETURN, allReturns = true,
          id = "zoom-lanes-end")
    public static void zoomLanesEnd(@This btO list) {
        LaneLevel.end();
    }

    @Hook(target = btO.class, method = "cfM(ILjava/util/List;Ljava/util/List;)V", at = At.ENTRY,
          id = "zoom-chosen-lanes-begin")
    public static void zoomChosenLanesBegin(@This btO list) {
        beginLaneZoom(list);
    }

    @Hook(target = btO.class, method = "cfM(ILjava/util/List;Ljava/util/List;)V", at = At.BEFORE_RETURN,
          allReturns = true, id = "zoom-chosen-lanes-end")
    public static void zoomChosenLanesEnd(@This btO list) {
        LaneLevel.end();
    }

    private static void beginLaneZoom(btO list) {
        try {
            LaneAnchor.forget(list);
            LaneLevel.begin(list);
        } catch (Throwable failure) {
            reportFailure(failure);
        }
    }

    // A lane zoom's settle step scrolls to keep its own sense of place, unless the layout already kept the pointer's lane
    @Hook(target = btO.class, method = "cfM(DLjava/util/List;)V", at = At.REPLACE_CALL, callOwner = btO.class,
          call = "cfM(JJJJFFZ)V", occurrence = 1, id = "settle-scroll")
    public static void settleScroll(btO list, long x, long y, long width, long height, float alignX, float alignY,
                                    boolean flag) {
        if (!LaneAnchor.anchored(list))
            list.cfM(x, y, width, height, alignX, alignY, flag); // scroll a rectangle into view
    }

    @Hook(target = btO.class, method = "cfM(DLjava/util/List;)V", at = At.REPLACE_CALL, callOwner = btO.class,
          call = "cfM(JJJJFFZ)V", occurrence = 2, id = "settle-selection-scroll")
    public static void settleSelectionScroll(btO list, long x, long y, long width, long height, float alignX,
                                             float alignY, boolean flag) {
        if (!LaneAnchor.anchored(list))
            list.cfM(x, y, width, height, alignX, alignY, flag);
    }

    // Row zoom steps start from the level and report what they set; a group row only follows the level
    @Hook(target = bsB.class, method = "cfM(I)V", at = At.REPLACE_CALL, callOwner = dXk.class, call = "ASH()J",
          occurrence = 1, id = "row-step-height")
    public static long rowStepHeight(dXk cell) {
        return LaneLevel.levelOf(cell.ASH()); // the cell's stored height
    }

    @Hook(target = bsB.class, method = "cfM(I)V", at = At.REPLACE_CALL, callOwner = dXk.class, call = "IwV(J)V",
          occurrence = 1, id = "row-step-set")
    public static void rowStepSet(dXk cell, long height) {
        LaneLevel.setHeight(cell, height);
    }

    @Hook(target = btR.class, method = "cfM(I)V", at = At.REPLACE_CALL, callOwner = dXk.class, call = "ASH()J",
          occurrence = 1, id = "lane-step-height")
    public static long laneStepHeight(dXk cell) {
        return LaneLevel.levelOf(cell.ASH());
    }

    @Hook(target = btR.class, method = "cfM(I)V", at = At.REPLACE_CALL, callOwner = dXk.class, call = "IwV(J)V",
          occurrence = 1, id = "lane-step-set")
    public static void laneStepSet(dXk cell, long height) {
        LaneLevel.setHeight(cell, height);
    }

    @Hook(target = btu.class, method = "cfM(I)V", at = At.REPLACE_CALL, callOwner = dXk.class, call = "ASH()J",
          occurrence = 1, id = "group-step-height")
    public static long groupStepHeight(dXk cell) {
        return LaneLevel.levelOf(cell.ASH());
    }

    // The mixer panel's width zoom runs with the shared level
    @Hook(target = aYO.class, method = "cfM(IZ)V", at = At.ENTRY, id = "zoom-widths-begin")
    public static void zoomWidthsBegin(@This aYO panel) {
        try {
            StripLevel.begin(panel);
        } catch (Throwable failure) {
            reportFailure(failure);
        }
    }

    @Hook(target = aYO.class, method = "cfM(IZ)V", at = At.BEFORE_RETURN, allReturns = true, id = "zoom-widths-end")
    public static void zoomWidthsEnd(@This aYO panel) {
        StripLevel.end();
    }

    // The strip's zoom step starts from the level and reports what it set
    @Hook(target = bvV.class, method = "cfM(I)V", at = At.REPLACE_CALL, callOwner = dXk.class, call = "pvS()J",
          occurrence = 1, id = "strip-step-width")
    public static long stripStepWidth(dXk cell) {
        return StripLevel.levelOf(cell.pvS()); // the cell's stored width
    }

    @Hook(target = bvV.class, method = "cfM(I)V", at = At.REPLACE_CALL, callOwner = dXk.class, call = "nVd(J)V",
          occurrence = 1, id = "strip-step-set")
    public static void stripStepSet(dXk cell, long width) {
        StripLevel.setWidth(cell, width);
    }

    // A wheel zoom along a panel's list finds a zoomer in the viewport under the pointer
    @Hook(target = dTA.class, method = "FzB(Ldve;Lcom/bitwig/base/geom/pCj;)LdTA;", at = At.ENTRY,
          id = "zoom-finder-input")
    public static void zoomFinderInput(@Arg(0) dve widget, @Arg(1) pCj axis) {
        FINDER_INPUT.set(new FinderInput(widget, axis.MRY())); // axis vertical
    }

    // With no zoomer found, a vertical zoom in the arranger or a horizontal one in the mixer zooms where it started
    @Hook(target = dTA.class, method = "FzB(Ldve;Lcom/bitwig/base/geom/pCj;)LdTA;", at = At.WRAP_RETURN,
          id = "zoom-finder-level")
    public static dTA zoomFinderLevel(@Return dTA found) {
        FinderInput input = FINDER_INPUT.get();
        FINDER_INPUT.remove();
        try {
            if (found != null || input == null || !(input.widget() instanceof dTA viewport))
                return found;
            boolean lanes = input.vertical() && LaneLevel.isWheelTarget(viewport);
            boolean strips = !input.vertical() && StripLevel.isWheelTarget(viewport);
            return lanes || strips ? viewport : found;
        } catch (Throwable failure) {
            reportFailure(failure);
            return found;
        }
    }

    // That zoom handler's axis along the list zooms the panel's level instead
    @Hook(target = dTF.class, method = "cfM(LdJN;)V", at = At.ENTRY, id = "zoom-handler-input")
    public static void zoomHandlerInput(@This dTF handler) {
        try {
            boolean vertical = handler.Hnt.MRY(); // handler's axis vertical
            dTA viewport = handler.MRY; // handler's viewport
            if (vertical && LaneLevel.isWheelTarget(viewport))
                pendingLevelZoom = LevelZoomAxis.lanes();
            else if (!vertical && StripLevel.isWheelTarget(viewport))
                pendingLevelZoom = LevelZoomAxis.strips();
            else
                pendingLevelZoom = null;
        } catch (Throwable failure) {
            pendingLevelZoom = null;
            reportFailure(failure);
        }
    }

    @Hook(target = dTF.class, method = "cfM(LdJN;)V", at = At.BEFORE_RETURN, id = "zoom-handler-done")
    public static void zoomHandlerDone() {
        pendingLevelZoom = null;
    }

    // The handler's lookup of its axis gets the pending level's stand-in
    @Hook(target = dTA.class, method = "FzB(Lcom/bitwig/base/geom/pCj;)LdSX;", at = At.WRAP_RETURN,
          id = "level-zoom-axis")
    public static dSX levelZoomAxis(@Return dSX axis) {
        LevelZoomAxis pending = pendingLevelZoom;
        if (pending == null)
            return axis;
        pendingLevelZoom = null;
        return pending;
    }

    private static void reportFailure(Throwable failure) {
        if (failureReported)
            return;
        failureReported = true;
        MOD.log("better zoom failed, Bitwig's own behaviour applies where it did", failure);
    }
}
