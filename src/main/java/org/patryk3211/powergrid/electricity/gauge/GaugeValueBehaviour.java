/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.gauge;

import net.minecraft.util.EnumFacing;
import net.minecraft.util.text.ITextComponent;
import org.patryk3211.powergrid.base.ISmartTile;
import org.patryk3211.powergrid.base.ScrollValueBehaviour;
import org.patryk3211.powergrid.utility.NumberFormats;
import org.patryk3211.powergrid.utility.Unit;

/** Measurement range selector of a meter (value box on top). */
public class GaugeValueBehaviour extends ScrollValueBehaviour {
    private final float[] values;

    public GaugeValueBehaviour(ITextComponent label, Unit unit, float[] values, ISmartTile be) {
        super(label, be);
        this.values = values;
        between(0, values.length - 1);
        withFormatter(i -> NumberFormats.formatPrecise(values[i]));
        unit(unit.getTranslationKey());
        onFace((t, dir) -> dir == EnumFacing.UP);
    }

    public float range() {
        return values[getValue()];
    }
}
