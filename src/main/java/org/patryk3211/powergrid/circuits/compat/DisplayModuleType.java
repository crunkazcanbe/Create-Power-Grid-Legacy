package org.patryk3211.powergrid.circuits.compat;

/** upstream electricity.modulardisplay.DisplayModuleType (copy for the display module component) */
public enum DisplayModuleType {
    ZERO_TO_NINE(0, "gui.modular_display.0 - 9", "zerotonine", 80f, 9f),
    NINE_TO_ZERO(1, "gui.modular_display.9 - 0", "ninetozero", 80f, 9f),
    ONE_TO_ZERO(2, "gui.modular_display.1 - 0", "onetozero", 80f, 9f),
    HEXADECIMAL(3, "gui.modular_display.hexadecimal", "zerotof", 112f, 15f),
    SYMBOLS(4, "gui.modular_display.symbols", "symbols", 80f, 8f),
    ALPHABET(5, "gui.modular_display.alphabet", "alphabet", 176f, 25f);

    private final int id;
    private final String key, displayTexture;
    private final float spriteWidth, characterCount;

    DisplayModuleType(int id, String key, String displayTexture, float spriteWidth, float characterCount) {
        this.id = id; this.key = key; this.displayTexture = displayTexture; this.spriteWidth = spriteWidth; this.characterCount = characterCount;
    }

    public int getId() { return id; }
    public String getDisplayTexture() { return displayTexture; }
    public float getSpriteWidth() { return spriteWidth; }
    public float getCharacterCount() { return characterCount; }
    public String getTranslationKey() { return key; }
    public static DisplayModuleType byId(int id) { return id >= 0 && id < values().length ? values()[id] : ZERO_TO_NINE; }
}
