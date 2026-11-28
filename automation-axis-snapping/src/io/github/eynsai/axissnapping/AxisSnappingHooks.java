package io.github.eynsai.axissnapping;

import bitwig.obf.dJM; // a pointer motion event of a drag, carrying its motion in UI pixels
import bml.api.Arg;
import bml.api.At;
import bml.api.Bml;
import bml.api.Hook;
import bml.api.This;
import com.bitwig.flt.widget.core.timeline.interaction.AbstractMoveValueEventDragAction;
import com.bitwig.flt.widget.core.timeline.interaction.InsertAndMoveValueEventDragAction;

import java.util.Map;
import java.util.WeakHashMap;

public final class AxisSnappingHooks {
    private static final Bml.Mod MOD = Bml.mod("automation-axis-snapping");

    // Each drag action keeps its own lock, created on its first motion; the action has identity equality
    private static final Map<AbstractMoveValueEventDragAction, AxisSnapping> DRAGS = new WeakHashMap<>();

    // The motion being applied on this thread, read back by the delta replacements
    private record FilteredMotion(dJM event, double deltaX, double deltaY) {}
    private static final ThreadLocal<FilteredMotion> CURRENT = new ThreadLocal<>();
    private static volatile boolean failureReported;

    // Filter each motion of a value event drag through its lock before Bitwig reads the deltas
    @Hook(target = AbstractMoveValueEventDragAction.class, method = "updateEditEvents(LdJM;)V", at = At.ENTRY,
          id = "filter-motion")
    public static void filterMotion(@This AbstractMoveValueEventDragAction action, @Arg(0) dJM event) {
        CURRENT.remove();
        try {
            boolean snappable = AxisSnappingSettings.enabled() && action.mAllowTimeEditing && action.mAllowValueEditing
                    && !(action instanceof InsertAndMoveValueEventDragAction);
            AxisSnapping snapping;
            synchronized (DRAGS) {
                snapping = DRAGS.computeIfAbsent(action, newDrag -> new AxisSnapping());
            }
            snapping.filter(event.vpw(), event.ERO(), snappable); // horizontal, vertical motion
            CURRENT.set(new FilteredMotion(event, snapping.outputX(), snapping.outputY()));
        } catch (Throwable failure) {
            if (!failureReported)
                MOD.log("axis snapping failed, drags move freely", failure);
            failureReported = true;
        }
    }

    // Bitwig's read of the horizontal motion gets the filtered value
    @Hook(target = AbstractMoveValueEventDragAction.class, method = "updateEditEvents(LdJM;)V", at = At.REPLACE_CALL,
          callOwner = dJM.class, call = "vpw()D", occurrence = 1, id = "snapped-motion-x")
    public static double snappedMotionX(dJM event) {
        FilteredMotion motion = CURRENT.get();
        return motion != null && motion.event() == event ? motion.deltaX() : event.vpw();
    }

    // Bitwig's read of the vertical motion gets the filtered value
    @Hook(target = AbstractMoveValueEventDragAction.class, method = "updateEditEvents(LdJM;)V", at = At.REPLACE_CALL,
          callOwner = dJM.class, call = "ERO()D", occurrence = 1, id = "snapped-motion-y")
    public static double snappedMotionY(dJM event) {
        FilteredMotion motion = CURRENT.get();
        return motion != null && motion.event() == event ? motion.deltaY() : event.ERO();
    }
}
