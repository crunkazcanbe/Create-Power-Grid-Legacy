package org.patryk3211.powergrid.electricity.wire;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Wire materials (upstream data/powergrid/powergrid/wire_types/*.json, same numbers). {@code light} wires go straight into
 * devices; heavy (iron) wire needs heavy terminals (HV switches, transformers, heavy connectors).
 */
public final class WireType {
    public static final Map<String, WireType> TYPES = new LinkedHashMap<>();

    public final String id;
    public final float resistancePerItem, itemsPerMeter, maximumLength, horizontalCoefficient, verticalCoefficient, thermalMass, maximumCurrent, wireThickness;
    public final boolean colorable, cord, insulated, light;
    public final String texture;

    private WireType(String id, float resistancePerItem, float itemsPerMeter, float maximumLength, float hc, float vc, float thermalMass,
                     float maximumCurrent, float wireThickness, boolean colorable, boolean cord, boolean insulated, boolean light, String texture) {
        this.id = id; this.resistancePerItem = resistancePerItem; this.itemsPerMeter = itemsPerMeter; this.maximumLength = maximumLength;
        this.horizontalCoefficient = hc; this.verticalCoefficient = vc; this.thermalMass = thermalMass; this.maximumCurrent = maximumCurrent;
        this.wireThickness = wireThickness; this.colorable = colorable; this.cord = cord; this.insulated = insulated; this.light = light;
        this.texture = texture;
    }

    public float dissipationFactor() { return maximumCurrent * maximumCurrent * resistancePerItem / 150; }

    static {
        add(new WireType("wire", 0.0015f, 0.5f, 24, 1.01f, 1.2f, 1.0f, 80, 0.0625f, false, false, false, true, "powergrid:textures/special/copper_wire.png"));
        add(new WireType("iron_wire", 0.005f, 0.5f, 64, 1.0075f, 1.125f, 2.0f, 160, 0.125f, false, false, false, false, "powergrid:textures/special/iron_wire.png"));
        add(new WireType("golden_wire", 0.003f, 0.5f, 12, 1.02f, 1.4f, 0.8f, 160, 0.0625f, false, false, false, true, "powergrid:textures/special/golden_wire.png"));
        add(new WireType("insulated_copper_wire", 0.0015f, 0.5f, 16, 1.01f, 1.2f, 1.2f, 70, 0.09375f, true, false, true, true, "powergrid:textures/special/insulated_wire.png"));
        add(new WireType("cord", 0.0015f, 0.5f, 16, 1.005f, 1.005f, 2.0f, 60, 0.125f, true, true, true, true, "powergrid:textures/special/insulated_wire.png"));
        add(new WireType("string_light_cord", 0.0015f, 0.5f, 16, 1.005f, 1.005f, 2.0f, 60, 0.125f, false, true, true, true, "powergrid:textures/special/insulated_wire.png"));
    }

    private static void add(WireType t) { TYPES.put(t.id, t); }

    public static WireType get(String id) { return TYPES.getOrDefault(id, TYPES.get("wire")); }
}
