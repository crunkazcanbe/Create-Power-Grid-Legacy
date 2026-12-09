/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * the Registrate component entries as a plain static registry (same ids, footprints, pads and items).
 */
package org.patryk3211.powergrid.circuits.components;

import net.minecraft.util.ResourceLocation;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.circuits.schematic.ComponentFootprint;

import java.util.function.Function;
import java.util.function.UnaryOperator;

public class Components {
    public static final ViaComponent VIA = reg("via", ViaComponent::new, 1, 1, b -> b.addPad(0, 0), "create:ingredient", "nuggetCopper");
    public static final LabelComponent LABEL = reg("label", LabelComponent::new, 3, 1, b -> b.withOutline(), "minecraft:paper", null);
    public static final ElectronTubeComponent TRIODE = reg("triode", ElectronTubeComponent::new, 3, 3, b -> b .addPadSharedText(0, 0, 2, "tube.anode") .addPadSharedText(1, 1, 0, "tube.cathode") .addPadSharedText(2, 0, 1, "tube.grid") .addPadSharedText(0, 2, 3, "tube.heater") .addPadSharedText(2, 2, 4, "tube.heater") .withItem().withOutline(), "powergrid:triode", null);
    public static final PentodeComponent PENTODE = reg("pentode", PentodeComponent::new, 3, 3, b -> b .addPadSharedText(0, 0, 2, "tube.anode") .addPad(1, 0, 5, "Screen", "G2") .addPadSharedText(2, 0, 1, "tube.grid") .addPadSharedText(1, 1, 0, "tube.cathode") .addPadSharedText(0, 2, 3, "tube.heater") .addPadSharedText(2, 2, 4, "tube.heater") .withItem().withOutline(), "powergrid:pentode", null);
    public static final ThyratronComponent THYRATRON = reg("thyratron", ThyratronComponent::new, 3, 3, b -> b .addPadSharedText(1, 1, 0, "tube.cathode") .addPadSharedText(1, 0, 1, "tube.grid") .addPadSharedText(0, 2, 3, "tube.heater") .addPadSharedText(2, 2, 4, "tube.heater") .withItem().withOutline(), "powergrid:thyratron", null);
    public static final VFETComponent VFET = reg("vfet", VFETComponent::new, 3, 3, b -> b .addPad(0, 0, 0, "Drain", "D") .addPad(2, 0, 1, "Source", "S") .addPad(1, 2, 2, "Gate", "G") .withItem().withOutline(), "powergrid:vfet", null);
    public static final NPNComponent BJT_NPN = reg("bjt_npn", NPNComponent::new, 3, 2, b -> b .addPad(0, 0, 0, "Collector", "C") .addPad(2, 0, 2, "Emitter", "E") .addPad(1, 1, 1, "Base", "B") .withItem().withOutline(), "powergrid:bjt_npn", null);
    public static final PNPComponent BJT_PNP = reg("bjt_pnp", PNPComponent::new, 3, 2, b -> b .addPad(2, 0, 0, "Collector", "C") .addPad(0, 0, 2, "Emitter", "E") .addPad(1, 1, 1, "Base", "B") .withItem().withOutline(), "powergrid:bjt_pnp", null);
    public static final RegulatorTubeComponent REGULATOR_TUBE = reg("regulator_tube", RegulatorTubeComponent::new, 3, 3, b -> b .addPadSharedText(0, 1, 0, "generic.anode", "generic.anode.short") .addPadSharedText(2, 1, 1, "generic.cathode", "generic.cathode.short") .withItem().withOutline(), "powergrid:regulator_tube", null);
    public static final BarretterTubeComponent BARRETTER_TUBE = reg("barretter_tube", BarretterTubeComponent::new, 2, 2, b -> b .addPad(0, 0, 0) .addPad(1, 1, 1) .withItem().withOutline(), "powergrid:barretter_tube", null);
    public static final NeonBulbComponent NEON_BULB = reg("neon_bulb", NeonBulbComponent::new, 2, 2, b -> b .addPad(0, 0, 0) .addPad(1, 1, 1) .withItem().withOutline(), "powergrid:neon_bulb", null);
    public static final LightBulbComponent LIGHT_BULB = reg("light_bulb", LightBulbComponent::new, 3, 3, b -> b .addPad(0, 1, 0) .addPad(2, 1, 1) .withItem().withOutline(), "powergrid:lv_light_bulb", null);
    public static final ConnectorComponent CONNECTOR = reg("connector", ConnectorComponent::new, 3, 3, b -> b .addPad(1, 1, 0) .withOutline(), "powergrid:wire_connector", null);
    public static final SwitchComponent SWITCH = reg("switch", SwitchComponent::new, 4, 3, b -> b .addPad(0, 1, 0) .addPad(3, 1, 1) .withItem().withOutline(), "powergrid:lv_switch", null);
    public static final RelayComponent RELAY = reg("relay", RelayComponent::new, 4, 3, b -> b .addPadSharedText(0, 0, 0, "relay.coil", null) .addPadSharedText(0, 2, 1, "relay.coil", null) .addPadSharedText(2, 0, 2, "relay.nc", "relay.nc.short") .addPadSharedText(3, 1, 3, "relay.cc", "relay.cc.short") .addPadSharedText(2, 2, 4, "relay.no", "relay.no.short") .withItem().withOutline(), "powergrid:relay", null);
    public static final DoubleRelayComponent RELAY_DPDT = reg("relay_dpdt", DoubleRelayComponent::new, 5, 3, b -> b .addPadSharedText(0, 0, 0, "relay.coil", null) .addPadSharedText(0, 2, 1, "relay.coil", null) .addPadSharedText(2, 0, 2, "relay.nc", "relay.nc.short") .addPadSharedText(2, 1, 3, "relay.cc", "relay.cc.short") .addPadSharedText(2, 2, 4, "relay.no", "relay.no.short") .addPadSharedText(4, 0, 5, "relay.nc", "relay.nc.short") .addPadSharedText(4, 1, 6, "relay.cc", "relay.cc.short") .addPadSharedText(4, 2, 7, "relay.no", "relay.no.short") .withItem().withOutline(), "powergrid:relay_dpdt", null);
    public static final ResistorComponent RESISTOR = reg("resistor", ResistorComponent::new, 5, 3, b -> b .addPad(0, 1, 0) .addPad(4, 1, 1) .withItem().withOutline(), "powergrid:resistor", null);
    public static final RedstoneRelayComponent REDSTONE_RELAY = reg("redstone_relay", RedstoneRelayComponent::new, 3, 5, b -> b .addPad(1, 0, 0) .addPad(1, 4, 1) .withItem().withArrow().withOutline(), "powergrid:redstone_relay", null);
    public static final VoltageGaugeComponent VOLTAGE_GAUGE = reg("voltage_gauge", VoltageGaugeComponent::new, 5, 5, b -> b .addPad(2, 0, 0) .addPad(2, 4, 1) .withItem().withArrow().withOutline(), "powergrid:voltage_gauge", null);
    public static final CurrentGaugeComponent CURRENT_GAUGE = reg("current_gauge", CurrentGaugeComponent::new, 5, 5, b -> b .addPad(2, 0, 0) .addPad(2, 4, 1) .withItem().withArrow().withOutline(), "powergrid:current_gauge", null);
    public static final DiodeComponent DIODE = reg("diode", DiodeComponent::new, 5, 3, b -> b .addPadSharedText(0, 1, 0, "generic.cathode", "generic.cathode.short") .addPadSharedText(4, 1, 1, "generic.anode", "generic.anode.short") .withItem().withOutline(), "powergrid:diode", null);
    public static final CapacitorComponent CAPACITOR = reg("capacitor", CapacitorComponent::new, 3, 3, b -> b .addPad(0, 1, 0) .addPad(2, 1, 1) .withItem().withOutline(), "powergrid:capacitor", null);
    public static final InductorComponent INDUCTOR = reg("inductor", InductorComponent::new, 3, 3, b -> b .addPad(0, 1, 0) .addPad(2, 1, 1) .withItem().withOutline(), "powergrid:copper_coil", null);
    public static final ButtonComponent BUTTON = reg("button", ButtonComponent::new, 3, 3, b -> b .addPad(0, 1, 0) .addPad(2, 1, 1) .withItem().withOutline(), "powergrid:lv_button", null);
    public static final PotentiometerComponent POTENTIOMETER = reg("potentiometer", PotentiometerComponent::new, 5, 5, b -> b .addPad(1, 2, 0) .addPad(2, 3, 1) .addPad(3, 2, 2) .withItem().withOutline(), "powergrid:potentiometer", null);
    public static final VaristorComponent VARISTOR = reg("varistor", VaristorComponent::new, 4, 4, b -> b .addPad(0, 1, 0) .addPad(3, 2, 1) .withItem().withOutline(), "powergrid:varistor", null);
    public static final FuseHolderComponent FUSE_HOLDER = reg("fuse_holder", FuseHolderComponent::new, 4, 3, b -> b .addPad(0, 1, 0) .addPad(3, 1, 1) .withItem().withOutline(), "powergrid:fuse_holder", null);
    public static final ModularDisplayComponent DISPLAY_MODULE = reg("display_module", ModularDisplayComponent::new, 4, 4, b -> b .addPadSharedText(0, 1, 0, "generic.positive", "generic.positive.short") .addPadSharedText(3, 2, 1, "generic.negative", "generic.negative.short") .addPadSharedText(2, 0, 2, "display_module.reset", "display_module.reset.short") .withItem().withOutline(), "powergrid:display_module", null);

    private static <T extends Component> T reg(String name, Function<ComponentFootprint, T> factory, int w, int h,
                                               UnaryOperator<ComponentFootprint.Builder> footprint, String item, String ore) {
        var sharedKeyBase = "component." + PowerGrid.MOD_ID;
        var builder = footprint.apply(new ComponentFootprint.Builder(w, h, sharedKeyBase + "." + name, sharedKeyBase));
        return ComponentRegistry.register(new ResourceLocation(PowerGrid.MOD_ID, name), factory.apply(builder.build()), item, ore);
    }

    @SuppressWarnings("EmptyMethod")
    public static void register() { /* Initialize static fields. */ }
}
