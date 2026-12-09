package org.patryk3211.powergrid.collections.groups;

/** registration of the PowerChip device group (blocks, items, tiles, packets, guis, per-block config values) */
public final class PowerChipGroup {
    private PowerChipGroup() {}
    public static void init() {
        // Create: Power Chip (AmeliaCute, MIT): its components join the circuit editor here; items live in the powerchip mod
        xyz.amycute.powerchip.PowerChips.registerComponents();
    }
}
