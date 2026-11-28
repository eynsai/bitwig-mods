package io.github.eynsai.scrollactions;

import bitwig.obf.dJN; // a wheel event for a widget
import bitwig.obf.dSX; // a viewport's scroll offset and zoom along one axis
import bitwig.obf.dTA; // the scroll viewport, which almost every scrollable panel is
import bitwig.obf.dTE; // the scroll handler a viewport gives a wheel event
import bitwig.obf.dTF; // the zoom handler a viewport gives a wheel event
import bitwig.obf.dsc; // a wheel handler, which also takes pinches
import bitwig.obf.dwm; // a pinch handler
import bitwig.obf.eoW; // the modifier keys held during an event
import io.github.eynsai.scrollactions.ScrollActionsSettings.Input;
import bml.api.Arg;
import bml.api.At;
import bml.api.Bml;
import bml.api.Hook;
import bml.api.Return;
import bml.api.This;
import com.bitwig.base.geom.pCj; // an axis: horizontal or vertical

public final class ScrollActionsHooks {
    private static final Bml.Mod MOD = Bml.mod("scroll-actions");
    private static volatile boolean failureReported;

    // The viewport's wheel decision follows the table instead of Bitwig's modifier rules
    @Hook(target = dTA.class, method = "cfM(DDLcom/bitwig/base/geom/pCj;LeoW;)Ldsc;", at = At.WRAP_RETURN,
          allReturns = true, id = "wheel-decision")
    public static dsc decide(@Return dsc bitwigHandler, @This dTA viewport, @Arg(2) pCj inputAxis,
                             @Arg(3) eoW keys) {
        return wheelHandler(bitwigHandler, viewport, inputAxis, keys);
    }

    // Trackpad input Bitwig sends straight to panning follows the same table; other widgets keep their own handling
    @Hook(target = dTA.class, method = "MRY(DDLcom/bitwig/base/geom/pCj;LeoW;)Ldsc;", at = At.WRAP_RETURN,
          allReturns = true, id = "pan-lookup")
    public static dsc pan(@Return dsc bitwigHandler, @This dTA viewport, @Arg(2) pCj inputAxis, @Arg(3) eoW keys) {
        return wheelHandler(bitwigHandler, viewport, inputAxis, keys);
    }

    // The table's handler for the keys, along the other axis for sideways input
    private static dsc wheelHandler(dsc bitwigHandler, dTA viewport, pCj inputAxis, eoW keys) {
        try {
            if (viewport.vpw) // the sampler's waveform panels, whose rules stay Bitwig's
                return bitwigHandler;
            int combination = ScrollActionsSettings.combination(keys.cfM(), keys.Hnt(), keys.IwV()); // Shift, Ctrl, Alt
            ScrollAction action = ScrollActionsSettings.action(Input.WHEEL, combination);
            return handlerFor(inputAxis.MRY() ? action : action.turned(), viewport); // axis vertical
        } catch (Throwable failure) {
            reportFailure(failure);
            return bitwigHandler;
        }
    }

    // A pinch follows its own table
    @Hook(target = dTA.class, method = "a_(DDLeoW;)Ldwm;", at = At.WRAP_RETURN, allReturns = true,
          id = "pinch-lookup")
    public static dwm pinch(@Return dwm bitwigHandler, @This dTA viewport, @Arg(2) eoW keys) {
        try {
            int combination = ScrollActionsSettings.combination(keys.cfM(), keys.Hnt(), keys.IwV()); // Shift, Ctrl, Alt
            return handlerFor(ScrollActionsSettings.action(Input.PINCH, combination), viewport);
        } catch (Throwable failure) {
            reportFailure(failure);
            return bitwigHandler;
        }
    }

    // A handler turning a pinch into a smooth zoom marks it, so the zoom takes the pinch multiplier
    @Hook(target = dsc.class, method = "cfM(LdJO;)V", at = At.ENTRY, id = "pinch-begin")
    public static void pinchBegin(@This dsc handler) {
        ScrollSpeeds.beginPinch(handler);
    }

    @Hook(target = dsc.class, method = "cfM(LdJO;)V", at = At.REPLACE_CALL, callOwner = eoW.class, call = "cfM()Z",
          occurrence = 1, id = "pinch-fine")
    public static boolean pinchFine(eoW keys) {
        return ScrollSpeeds.pinchShift(keys.cfM()); // Shift held
    }

    @Hook(target = dsc.class, method = "cfM(LdJO;)V", at = At.BEFORE_RETURN, allReturns = true, id = "pinch-end")
    public static void pinchEnd() {
        ScrollSpeeds.endPinch();
    }

    // The nearest viewport from here outwards that can scroll or zoom along the action's axis handles it
    private static dsc handlerFor(ScrollAction action, dTA viewport) {
        if (action == ScrollAction.NOTHING)
            return null;
        pCj axis = pCj.cfM(action.horizontal); // the axis, horizontal for true
        dTA owner = action.zoom ? dTA.FzB(viewport, axis) : dTA.cfM(viewport, axis); // the zoom or scroll finder
        if (owner == null)
            return null;
        dsc handler = action.zoom ? owner.Hnt(axis) : owner.MRY(axis); // a new zoom or scroll handler
        ScrollSpeeds.markFast(handler, action.fast);
        return handler;
    }

    // Scrolling: note the event's speed before Bitwig reads Shift, the step size and the pixel distance
    @Hook(target = dTE.class, method = "cfM(LdJN;)V", at = At.ENTRY, id = "scroll-input")
    public static void scrollInput(@This dTE handler, @Arg(0) dJN event) {
        try {
            ScrollSpeeds.beginScroll(handler, handler.Hnt.MRY(), event.E3().cfM()); // axis vertical, Shift held
        } catch (Throwable failure) {
            ScrollSpeeds.end();
            reportFailure(failure);
        }
    }

    // Bitwig's Shift reads, which shorten click scrolls and lengthen smooth ones, see Shift only where Bitwig chose
    @Hook(target = dTE.class, method = "cfM(LdJN;)V", at = At.REPLACE_CALL, callOwner = eoW.class, call = "cfM()Z",
          occurrence = 1, id = "scroll-shift-clicks")
    public static boolean scrollShiftClicks(eoW keys) {
        return ScrollSpeeds.scrollShift(keys.cfM());
    }

    @Hook(target = dTE.class, method = "cfM(LdJN;)V", at = At.REPLACE_CALL, callOwner = eoW.class, call = "cfM()Z",
          occurrence = 2, id = "scroll-shift-pixels")
    public static boolean scrollShiftPixels(eoW keys) {
        return ScrollSpeeds.scrollShift(keys.cfM());
    }

    @Hook(target = dTE.class, method = "cfM(LdJN;)V", at = At.REPLACE_CALL, callOwner = dTA.class, call = "mvz()D",
          occurrence = 1, id = "scroll-click-step")
    public static double scrollClickStep(dTA viewport) {
        return viewport.mvz() * ScrollSpeeds.speed(); // the viewport's step size for one click
    }

    @Hook(target = dTE.class, method = "cfM(LdJN;)V", at = At.REPLACE_CALL, callOwner = dTA.class, call = "eLY(J)J",
          occurrence = 1, id = "scroll-pixels")
    public static long scrollPixels(dTA viewport, long pixels) {
        return ScrollSpeeds.scaledPixels(viewport.eLY(pixels)); // the viewport's pixel distance for the input
    }

    // Zooming: clicks become the smooth distance that zooms as far, so any speed applies, and smooth input scales
    @Hook(target = dTF.class, method = "cfM(LdJN;)V", at = At.ENTRY, id = "zoom-input")
    public static void zoomInput(@This dTF handler) {
        try {
            ScrollSpeeds.beginZoom(handler, handler.Hnt.MRY()); // axis vertical
        } catch (Throwable failure) {
            ScrollSpeeds.end();
            reportFailure(failure);
        }
    }

    @Hook(target = dTF.class, method = "cfM(LdJN;)V", at = At.REPLACE_CALL, callOwner = dSX.class, call = "cfM(ID)V",
          occurrence = 1, id = "zoom-clicks")
    public static void zoomClicks(dSX axis, int clicks, double anchor) {
        if (ScrollSpeeds.speed() == 1.0)
            axis.cfM(clicks, anchor); // Bitwig's click zoom
        else
            axis.MRY(ScrollSpeeds.zoomClickPixels(clicks), anchor); // Bitwig's smooth zoom
    }

    @Hook(target = dTF.class, method = "cfM(LdJN;)V", at = At.REPLACE_CALL, callOwner = dSX.class, call = "MRY(ID)V",
          occurrence = 1, id = "zoom-pixels")
    public static void zoomPixels(dSX axis, int pixels, double anchor) {
        axis.MRY((int) ScrollSpeeds.scaledPixels(pixels), anchor);
    }

    private static void reportFailure(Throwable failure) {
        if (failureReported)
            return;
        failureReported = true;
        MOD.log("scroll actions failed, Bitwig's own wheel handling applies", failure);
    }
}
