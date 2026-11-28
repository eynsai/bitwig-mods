package io.github.eynsai.scrollactions;

import io.github.eynsai.scrollactions.ScrollActionsSettings.Input;
import bml.preferences.Page;
import bml.preferences.PreferenceProvider;
import bml.preferences.Preferences;
import bml.preferences.Section;

import java.util.List;

public final class ScrollActionsPreferences implements PreferenceProvider {

    @Override
    public void declare(Preferences preferences) {

        // Sections on the Mods page sort by title, so the shared speeds take the bare title and come first
        Page mods = preferences.page("mods", "Mods");
        Section speeds = preferences.section(mods, "scroll_actions", "Scroll Actions");
        Section pinch = preferences.section(mods, "scroll_actions_pinch", "Scroll Actions: Pinch");
        Section wheel = preferences.section(mods, "scroll_actions_wheel", "Scroll Actions: Wheel");

        // Base speeds multiply Bitwig's own steps, and the multipliers stack on them, shared by every input
        double min = ScrollActionsSettings.MIN_SPEED, max = ScrollActionsSettings.MAX_SPEED;
        preferences.number("scroll_speed", "Pan speed", min, max).in(speeds)
                .value(ScrollActionsSettings::scrollSpeed, ScrollActionsSettings::setScrollSpeed);
        preferences.number("zoom_speed", "Zoom speed", min, max).in(speeds)
                .value(ScrollActionsSettings::zoomSpeed, ScrollActionsSettings::setZoomSpeed);
        preferences.number("fast_multiplier", "Fast multiplier", min, max).in(speeds)
                .value(ScrollActionsSettings::fastMultiplier, ScrollActionsSettings::setFastMultiplier);
        preferences.number("pinch_multiplier", "Pinch multiplier", min, max).in(speeds)
                .value(ScrollActionsSettings::pinchMultiplier, ScrollActionsSettings::setPinchMultiplier);

        // One dropdown per key combination in each input's section
        declareRows(preferences, wheel, Input.WHEEL, ScrollAction.values());
        declareRows(preferences, pinch, Input.PINCH, ScrollAction.PINCH_CHOICES);
    }

    // Each dropdown shows the stored action's place among the input's choices
    private static void declareRows(Preferences preferences, Section section, Input input, ScrollAction[] choices) {
        List<ScrollAction> choiceList = List.of(choices);
        String[] labels = choiceList.stream().map(choice -> choice.label).toArray(String[]::new);
        for (int combination : ScrollActionsSettings.DISPLAY_ORDER)
            preferences.dropdown(ScrollActionsSettings.key(input, combination), keysLabel(combination), labels)
                    .in(section)
                    .value(() -> Math.max(0, choiceList.indexOf(ScrollActionsSettings.action(input, combination))),
                            position -> ScrollActionsSettings.setAction(input, combination, choiceList.get(position)));
    }

    private static String keysLabel(int combination) {
        String keys = ((combination & ScrollActionsSettings.CONTROL) != 0 ? " + Ctrl" : "")
                + ((combination & ScrollActionsSettings.ALT) != 0 ? " + Alt" : "")
                + ((combination & ScrollActionsSettings.SHIFT) != 0 ? " + Shift" : "");
        return keys.isEmpty() ? "No keys" : keys.substring(3);
    }
}
