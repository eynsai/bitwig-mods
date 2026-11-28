package io.github.eynsai.betterzoom;

import bitwig.obf.dSX; // a viewport's scroll offset and zoom along one axis

import java.util.function.IntConsumer;

// Stands in for a panel's axis along its track list during a wheel zoom, zooming that panel's shared level instead
final class LevelZoomAxis extends dSX {

    // Bitwig's smooth zoom doubles sizes every ZOOM_PIXELS_PER_DOUBLING pixels; a click zooms by 1 + ZOOM_STEP_FACTOR
    static final double ZOOM_PIXELS_PER_DOUBLING = 300.0;
    private static final double ZOOM_STEP_FACTOR = 1.0 / 3.0;
    private static final double PIXELS_PER_ZOOM_CLICK =
            ZOOM_PIXELS_PER_DOUBLING * Math.log1p(ZOOM_STEP_FACTOR) / Math.log(2);

    // A level's exact size may lead its stored size by this much (UI units) before it resyncs
    static final double MAX_LEAD = 16.0;

    // Created on first use, on Bitwig's UI thread
    private static LevelZoomAxis lanes;
    private static LevelZoomAxis strips;

    private final IntConsumer zoomBy;

    private LevelZoomAxis(IntConsumer zoomBy) {
        this.zoomBy = zoomBy;
    }

    static LevelZoomAxis lanes() {
        if (lanes == null)
            lanes = new LevelZoomAxis(LaneLevel::zoomBy);
        return lanes;
    }

    static LevelZoomAxis strips() {
        if (strips == null)
            strips = new LevelZoomAxis(StripLevel::zoomBy);
        return strips;
    }

    // Bitwig's click zoom, as the smooth distance that zooms as far
    @Override
    public void cfM(int clicks, double anchor) {
        zoomBy.accept((int) Math.round(clicks * PIXELS_PER_ZOOM_CLICK));
    }

    // Bitwig's smooth zoom
    @Override
    public void MRY(int pixels, double anchor) {
        zoomBy.accept(pixels);
    }
}
