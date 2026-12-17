package org.patryk3211.powergrid.collections;

/** Registration of the device groups (one call per ported package). */
public final class Groups {
    private Groups() {}
    public static void init() {
        org.patryk3211.powergrid.collections.groups.MetersGroup.init();
        org.patryk3211.powergrid.collections.groups.LightsGroup.init();
        org.patryk3211.powergrid.collections.groups.SwitchingGroup.init();
        org.patryk3211.powergrid.collections.groups.KineticsGroup.init();
        org.patryk3211.powergrid.collections.groups.StorageGroup.init();
        org.patryk3211.powergrid.collections.groups.CircuitsGroup.init();
        org.patryk3211.powergrid.collections.groups.PowerChipGroup.init();
        // Create: Power Components (MoreGrid contributors, MIT): its components join the circuit editor here
        com.feb.moregrid.MoreGrid.registerComponents();
    }
}
