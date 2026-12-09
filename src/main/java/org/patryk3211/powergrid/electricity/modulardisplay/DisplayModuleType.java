/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.modulardisplay;

/** The six flip-sheet kinds a display module can hold (sprite sheet name, sheet width, characters before the blank page). */
public enum DisplayModuleType {
    ZERO_TO_NINE("gui.modular_display.0 - 9", "zerotonine", "zerotonine", 80f, 9),
    NINE_TO_ZERO("gui.modular_display.9 - 0", "ninetozero", "ninetozero", 80f, 9),
    ONE_TO_ZERO("gui.modular_display.1 - 0", "onetozero", "onetozero", 80f, 9),
    HEXADECIMAL("gui.modular_display.hexadecimal", "hexadecimal", "zerotof", 112f, 15),
    SYMBOLS("gui.modular_display.symbols", "symbol", "symbols", 80f, 8),
    ALPHABET("gui.modular_display.alphabet", "alphabet", "alphabet", 176f, 25);

    public final String langKey;
    /** key in the saved module string (upstream DisplayModuleRegistry) */
    public final String serialKey;
    public final String texture;
    public final float spriteWidth;
    public final int characterCount;

    DisplayModuleType(String langKey, String serialKey, String texture, float spriteWidth, int characterCount) {
        this.langKey = langKey;
        this.serialKey = serialKey;
        this.texture = texture;
        this.spriteWidth = spriteWidth;
        this.characterCount = characterCount;
    }

    public static DisplayModuleType byId(int id) {
        return id >= 0 && id < values().length ? values()[id] : ZERO_TO_NINE;
    }
}
