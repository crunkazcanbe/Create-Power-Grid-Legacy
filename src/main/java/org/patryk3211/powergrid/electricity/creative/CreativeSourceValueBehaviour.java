/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.creative;

import net.minecraft.util.text.ITextComponent;
import org.patryk3211.powergrid.base.ISmartTile;
import org.patryk3211.powergrid.base.ScrollValueBehaviour;

import java.util.function.Consumer;

/** -500..500 steps; beyond +-250 every step is x100 (upstream's "x +100" / "x -100" board rows). */
public class CreativeSourceValueBehaviour extends ScrollValueBehaviour {
    private final float multiplier;
    private Consumer<Float> multipliedCallback;

    public CreativeSourceValueBehaviour(ITextComponent label, ISmartTile be, float multiplier) {
        super(label, be);
        this.multiplier = multiplier;
        between(-500, 500);
        withFormatter(i -> String.format("%.1f", processValue(i)));
        unit(multiplier == 1 ? "generic.unit.volt" : "generic.unit.amp");
    }

    public void withMultipliedCallback(Consumer<Float> callback) {
        this.multipliedCallback = callback;
        withCallback(i -> callback.accept(processValue(i)));
    }

    private float processValue(int i) {
        if(i > 250) {
            i = (i - 250) * 100;
        } else if(i < -250) {
            i = (i + 250) * 100;
        }
        return i * multiplier;
    }

    public float getMultipliedValue() {
        return processValue(getValue());
    }
}
