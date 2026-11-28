package io.github.eynsai.axissnapping;

import bml.api.Bml;
import bml.api.Settings;

// The user's axis snapping settings: stored in Patchbay's settings for this mod, cached for the drag hooks
final class AxisSnappingSettings {

    // Defaults, with distances in UI pixels after Bitwig's scaling
    static final boolean DEFAULT_ENABLED = true;
    static final double DEFAULT_AXIS_DISTANCE = 12;
    static final double DEFAULT_RELEASE_DISTANCE = 24;

    private static final Settings STORE = Bml.mod("automation-axis-snapping").settings();
    private static volatile boolean enabled = STORE.getBoolean("enabled", DEFAULT_ENABLED);
    private static volatile double axisDistance = STORE.getInt("axis_distance", (int) DEFAULT_AXIS_DISTANCE);
    private static volatile double releaseDistance = STORE.getInt("release_distance", (int) DEFAULT_RELEASE_DISTANCE);

    static boolean enabled() {
        return enabled;
    }

    static void setEnabled(Boolean value) {
        enabled = value;
        STORE.putBoolean("enabled", value);
    }

    static double axisDistance() {
        return axisDistance;
    }

    static void setAxisDistance(double value) {
        axisDistance = Math.round(value);
        STORE.putInt("axis_distance", (int) Math.round(value));
    }

    static double releaseDistance() {
        return releaseDistance;
    }

    static void setReleaseDistance(double value) {
        releaseDistance = Math.round(value);
        STORE.putInt("release_distance", (int) Math.round(value));
    }
}
