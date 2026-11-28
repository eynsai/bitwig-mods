package io.github.eynsai.axissnapping;

// One drag's axis lock: holds the point until the drag picks an axis, then constrains motion to it
final class AxisSnapping {

    // Each pixel along the axis cancels this many pixels of drift
    private static final double DRIFT_RECOVERY_RATIO = 2.0;

    private enum Axis { UNDECIDED, HORIZONTAL, VERTICAL, FREE }

    private Axis axis = Axis.UNDECIDED;
    private double score;
    private double deviation;
    private double outputX;
    private double outputY;

    double outputX() {
        return outputX;
    }

    double outputY() {
        return outputY;
    }

    // Filter one motion delta into the outputs; unsnappable drags and released locks pass it through
    void filter(double deltaX, double deltaY, boolean snappable) {
        outputX = deltaX;
        outputY = deltaY;
        if (!snappable || axis == Axis.FREE)
            return;

        // Hold the point still until horizontal-minus-vertical travel picks an axis; the deciding motion moves along it
        if (axis == Axis.UNDECIDED) {
            score += Math.abs(deltaX) - Math.abs(deltaY);
            outputX = 0;
            outputY = 0;
            if (Math.abs(score) <= AxisSnappingSettings.axisDistance())
                return;
            axis = score > 0 ? Axis.HORIZONTAL : Axis.VERTICAL;
            outputX = axis == Axis.HORIZONTAL ? deltaX : 0;
            outputY = axis == Axis.HORIZONTAL ? 0 : deltaY;
            return;
        }

        // Off-axis motion builds deviation, which on-axis motion bleeds back toward zero
        boolean horizontal = axis == Axis.HORIZONTAL;
        double along = horizontal ? deltaX : deltaY;
        double bleed = Math.abs(along) * DRIFT_RECOVERY_RATIO;
        double built = deviation + (horizontal ? deltaY : deltaX);
        built = built > 0 ? Math.max(0, built - bleed) : Math.min(0, built + bleed);

        // Enough deviation frees the point for the rest of the drag, discarding the deviation
        if (Math.abs(built) > AxisSnappingSettings.releaseDistance()) {
            axis = Axis.FREE;
            deviation = 0;
            return;
        }
        deviation = built;
        outputX = horizontal ? deltaX : 0;
        outputY = horizontal ? 0 : deltaY;
    }
}
