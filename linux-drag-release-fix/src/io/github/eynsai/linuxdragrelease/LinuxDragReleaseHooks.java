package io.github.eynsai.linuxdragrelease;

import bitwig.obf.drX; // the base of pointer drags, which hides the pointer and warps it back on release
import bitwig.obf.dve; // a widget
import bml.api.Arg;
import bml.api.At;
import bml.api.Bml;
import bml.api.Hook;
import bml.api.This;
import com.bitwig.flt.widget.core.timeline.XzI; // a timeline lane widget, converting time and value to positions
import com.bitwig.flt.widget.core.timeline.interaction.AbstractCurvatureDragAction;
import com.bitwig.flt.widget.core.timeline.interaction.AbstractValueEventDragAction;
import com.bitwig.flt.widget.core.timeline.interaction.pwQ; // where on an automation curve a drag started
import com.bitwig.windowing_system.Display;

public final class LinuxDragReleaseHooks {
    private static final Bml.Mod MOD = Bml.mod("linux-drag-release-fix");
    private static final boolean LINUX = System.getProperty("os.name", "").startsWith("Linux");
    private static volatile boolean failureReported;

    // The release warp held back until relative mode is off: its widget and position
    private record Warp(dve widget, double x, double y) {}
    private static final ThreadLocal<Warp> HELD_WARP = new ThreadLocal<>();

    // On release, hold the warp to the drag's end position until relative mode is off
    @Hook(target = drX.class, method = "UNj()V", at = At.REPLACE_CALL, callOwner = dve.class, call = "ucQ(DD)V",
          occurrence = 1, id = "hold-release-warp")
    public static void holdReleaseWarp(dve widget, double x, double y) {
        if (!LINUX) {
            widget.ucQ(x, y); // warp the pointer to a position on the widget
            return;
        }
        HELD_WARP.set(new Warp(widget, x, y));
    }

    // Then switch relative mode off and warp, so the warp's own motion is no longer read as the user's
    @Hook(target = drX.class, method = "UNj()V", at = At.REPLACE_CALL, callOwner = Display.class, call = "cfM(Z)V",
          occurrence = 1, id = "release-then-warp")
    public static void releaseThenWarp(Display display, boolean relative) {
        display.cfM(relative); // relative mouse mode on or off
        Warp warp = HELD_WARP.get();
        HELD_WARP.remove();
        if (warp != null)
            warp.widget().ucQ(warp.x(), warp.y());
    }

    // A curvature drag releases the pointer at the press time, horizontally
    @Hook(target = AbstractCurvatureDragAction.class, method = "validateMouseMoveX", at = At.OVERRIDE_INSTEAD,
          id = "curvature-release-x")
    public static double curvatureReleaseX(@This AbstractCurvatureDragAction action, @Arg(0) double x) {
        if (!LINUX)
            return x;
        try {
            return lane(action).r_(action.mMouseDownTime); // the x of a time
        } catch (Throwable failure) {
            reportFailure(failure);
            return x;
        }
    }

    // And on the reshaped curve's value at the press time, vertically
    @Hook(target = AbstractCurvatureDragAction.class, method = "validateMouseMoveY", at = At.OVERRIDE_INSTEAD,
          id = "curvature-release-y")
    public static double curvatureReleaseY(@This AbstractCurvatureDragAction action, @Arg(0) double y) {
        if (!LINUX)
            return y;
        try {
            pwQ location = action.mCurveLocation;
            if (location == null)
                return y;
            return lane(action).cfM(curveValueAtPress(action, location), location.E3()); // a value's y in its lane
        } catch (Throwable failure) {
            reportFailure(failure);
            return y;
        }
    }

    // The curve's value at the drag's press time, as Bitwig evaluates it for inserting a point there
    private static double curveValueAtPress(AbstractCurvatureDragAction action, pwQ location) {
        double sinceSegmentStart = action.mMouseDownTime - location.ODA(); // the location's time
        return location.eLY().cfM(location.hbP() + sinceSegmentStart, sinceSegmentStart < 0, location.wGc());
    }

    // The drag's lane, through the one widget getter the value drag base declares
    private static XzI lane(AbstractCurvatureDragAction action) {
        return (XzI) ((AbstractValueEventDragAction) action).getWidget();
    }

    private static void reportFailure(Throwable failure) {
        if (failureReported)
            return;
        failureReported = true;
        MOD.log("curvature release failed, the pointer is released where Bitwig puts it", failure);
    }
}
