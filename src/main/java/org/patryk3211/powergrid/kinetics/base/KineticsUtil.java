package org.patryk3211.powergrid.kinetics.base;

import nl.melonstudios.create.tileentity.TileEntityKinetic;
import org.patryk3211.powergrid.collections.ModdedConfigs;

import java.lang.reflect.Field;

/** Shared kinetic helpers (upstream PowerGrid.maxRPM, ElectricMotorBlockEntity constants, KineticBlockEntityAccessor). */
public final class KineticsUtil {
    private KineticsUtil() {}

    /** Create's max rotation speed (Create Legacy+ has no config for it: 256) */
    public static int maxRPM() { return 256; }

    public static final float CONVERSION_CONSTANT = (float) (60 * Math.PI / 2);
    public static final int AVERAGING_TICKS = 5;

    public static double calculateSpeed(double power, double torque) {
        return power / torque * CONVERSION_CONSTANT;
    }

    public static float torqueForStress() {
        return ModdedConfigs.server().kinetics.torqueForStress.getF();
    }

    private static Field flicker;

    /** upstream HACK: an electric motor removes the flicker score its own speed update added to the network members */
    public static void undoFlicker(TileEntityKinetic source) {
        if(!source.hasNetwork()) return;
        try {
            if(flicker == null) {
                flicker = TileEntityKinetic.class.getDeclaredField("flickerTally");
                flicker.setAccessible(true);
            }
            for(var entry : source.getOrCreateNetwork().members.keySet())
                flicker.setInt(entry, Math.max(entry.getFlickerScore() - 5, 0));
        } catch(Exception ignored) { }
    }
}
