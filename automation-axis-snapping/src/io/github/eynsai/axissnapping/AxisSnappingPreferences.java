package io.github.eynsai.axissnapping;

import bml.preferences.Page;
import bml.preferences.PreferenceProvider;
import bml.preferences.Preferences;
import bml.preferences.Section;

public final class AxisSnappingPreferences implements PreferenceProvider {

    @Override
    public void declare(Preferences preferences) {

        // The mod's own section on the Mods page that Patchbay's mods share
        Page mods = preferences.page("mods", "Mods");
        Section section = preferences.section(mods, "automation_axis_snapping", "Axis Snapping");

        // Switch snapping off, and tune when a drag locks to an axis and when it lets go
        preferences.checkbox("enabled", "Enable axis snapping when dragging automation")
                .in(section)
                .value(AxisSnappingSettings::enabled, AxisSnappingSettings::setEnabled);
        preferences.number("axis_distance", "Axis decision threshold", 1, 100).wholeNumbers()
                .in(section)
                .value(AxisSnappingSettings::axisDistance, AxisSnappingSettings::setAxisDistance);
        preferences.number("release_distance", "Unsnapping threshold", 1, 100).wholeNumbers()
                .in(section)
                .value(AxisSnappingSettings::releaseDistance, AxisSnappingSettings::setReleaseDistance);
    }
}
