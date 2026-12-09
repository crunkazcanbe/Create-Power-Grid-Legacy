/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * upstream's six module classes (ZeroToNine, NineToZero, OneToZero, Hexadecimal, Symbol, Alphabet) behave the same apart
 * from their sheet, so they are one immutable class keyed by DisplayModuleType; the saved string format is unchanged.
 */
package org.patryk3211.powergrid.electricity.modulardisplay;

import net.minecraft.item.EnumDyeColor;
import org.patryk3211.powergrid.PowerGrid;

import javax.annotation.Nullable;

public final class DisplayModule {
    public final DisplayModuleType type;
    private final int index;
    private final boolean halfClick;
    private final EnumDyeColor color;

    public DisplayModule(DisplayModuleType type, int index, boolean halfClick, EnumDyeColor color) {
        if(index < 0 || index > type.characterCount + 3) {
            PowerGrid.LOGGER.warn("Index must be 0-" + (type.characterCount + 3) + ", got: " + index);
            index = 0;
        }
        this.type = type;
        this.index = index;
        this.halfClick = halfClick;
        this.color = color;
    }

    public int getIndex() { return index; }
    public boolean getHalfClick() { return halfClick; }
    public EnumDyeColor getColor() { return color; }
    public String getDisplayTexture() { return "block/modular_display/" + type.texture; }
    public float getDisplayTextureSize() { return type.spriteWidth; }
    public int getDisplayTextureCharacterCount() { return type.characterCount; }

    public DisplayModule withIndex(int i) { return new DisplayModule(type, i, halfClick, color); }
    public DisplayModule withHalfClick(boolean h) { return new DisplayModule(type, index, h, color); }
    public DisplayModule withColor(EnumDyeColor c) { return new DisplayModule(type, index, halfClick, c); }

    public String serialize() {
        String s = type.serialKey + ":" + index + ":" + halfClick + ":" + color.getName();
        return type == DisplayModuleType.ALPHABET ? s + ":0" : s;
    }

    @Nullable
    public static DisplayModule deserialize(@Nullable String serialized) {
        if(serialized == null || serialized.trim().isEmpty()) return null;
        String[] parts = serialized.split(":");
        DisplayModuleType type = null;
        for(DisplayModuleType t : DisplayModuleType.values()) if(t.serialKey.equals(parts[0])) type = t;
        if(type == null || parts.length < 2) return null;
        try {
            int index = Integer.parseInt(parts[1]);
            boolean half = parts.length > 2 && Boolean.parseBoolean(parts[2]);
            EnumDyeColor color = EnumDyeColor.WHITE;
            if(parts.length > 3) for(EnumDyeColor c : EnumDyeColor.values()) if(c.getName().equals(parts[3])) color = c;
            return new DisplayModule(type, index, half, color);
        } catch(Exception e) {
            return null;
        }
    }
}
