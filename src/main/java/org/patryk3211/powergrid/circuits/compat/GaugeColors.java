package org.patryk3211.powergrid.circuits.compat;

import net.minecraft.util.text.TextFormatting;

/** measurementColor of upstream VoltageGaugeBlockEntity / CurrentGaugeBlockEntity */
public final class GaugeColors {
    private GaugeColors() {}
    public static TextFormatting voltage(float value, float max) {
        if (value < max * 0.01) return TextFormatting.DARK_GRAY;
        if (value < max * 0.5) return TextFormatting.GREEN;
        if (value < max * 0.75) return TextFormatting.BLUE;
        return TextFormatting.LIGHT_PURPLE;
    }
    public static TextFormatting current(float value, float max) {
        if (value < max * 0.01) return TextFormatting.DARK_GRAY;
        if (value < max * 0.5) return TextFormatting.GREEN;
        if (value < max * 0.75) return TextFormatting.YELLOW;
        return TextFormatting.RED;
    }
}
