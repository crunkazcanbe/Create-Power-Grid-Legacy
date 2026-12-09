/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.utility;

import net.minecraft.util.text.ITextComponent;

public enum Unit {
    VOLTAGE("generic.unit.volt"),
    CURRENT("generic.unit.amp"),
    POWER("generic.unit.watt"),
    RESISTANCE("generic.unit.ohm"),
    TEMPERATURE("generic.unit.temperature"),
    ENERGY("generic.unit.energy");

    private final String translationKey;

    Unit(String translationKey) {
        this.translationKey = translationKey;
    }

    public String getTranslationKey() {
        return translationKey;
    }

    public Lang.Builder get() {
        return Lang.translate(translationKey);
    }

    public ITextComponent getName() {
        return Lang.translateDirect(translationKey + ".name");
    }

    public String string() {
        return get().string();
    }

    public Lang.Builder formatWithPrefixes(double value) {
        Lang.Builder valueText = Lang.builder();
        if(Math.abs(value) < 1) {
            valueText.add(Lang.number(value * 1000)).text(" m").add(get());
        } else if(Math.abs(value) < 1000) {
            valueText.add(Lang.number(value)).text(" ").add(get());
        } else if(Math.abs(value) < 1000000) {
            valueText.add(Lang.number(value / 1000)).text(" k").add(get());
        } else {
            valueText.add(Lang.number(value / 1000000)).text(" M").add(get());
        }
        return valueText;
    }

    public ITextComponent format(double v) {
        return Lang.number(v).text(" ").add(get()).component();
    }
}
