/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.resistor;

import net.minecraft.util.text.ITextComponent;
import org.patryk3211.powergrid.base.ISmartTile;
import org.patryk3211.powergrid.base.ScrollValueBehaviour;
import org.patryk3211.powergrid.utility.NumberFormats;

import java.util.function.Consumer;

/** Resistance in E9 steps: 1,2,...,9 x 10^n (value i -> (i%9+1) * 10^(i/9 - min)). */
public class ResistorValueBehaviour extends ScrollValueBehaviour {
    private final int minOffset;

    public ResistorValueBehaviour(ITextComponent label, ISmartTile be, int minOffset, int max) {
        super(label, be);
        this.minOffset = minOffset;
        between(0, max);
        withFormatter(i -> NumberFormats.formatPrecise(exponentialValue(minOffset, i)));
        unit("generic.unit.ohm");
    }

    public ScrollValueBehaviour withResistanceCallback(Consumer<Float> resistanceCallback) {
        return super.withCallback(i -> resistanceCallback.accept(exponentialValue(minOffset, i)));
    }

    public static float exponentialValue(int min, int i) {
        var number = i % 9 + 1;
        var mult = Math.pow(10, i / 9 - min);
        return (float) (number * mult);
    }

    public float getResistance() {
        return exponentialValue(minOffset, value);
    }
}
