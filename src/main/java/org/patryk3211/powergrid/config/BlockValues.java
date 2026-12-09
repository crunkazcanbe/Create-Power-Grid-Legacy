package org.patryk3211.powergrid.config;

import net.minecraft.block.Block;
import net.minecraftforge.common.config.Configuration;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 1.12 replacement for Power Grid's CResistance / CStress / CThermal / ResistanceValues / ThermalValues: per-block numbers,
 * defaults set at registration (the values upstream gives through Registrate transforms), overridable in the server config.
 * Keys are block registry paths, optionally with ".suffix".
 */
public final class BlockValues {
    private BlockValues() {}

    public static final Map<String, Double> RESISTANCE = new LinkedHashMap<>();
    public static final Map<String, Double> IMPACT = new LinkedHashMap<>();
    public static final Map<String, Double> CAPACITY = new LinkedHashMap<>();
    public static final Map<String, Double> THERMAL_MASS = new LinkedHashMap<>();
    public static final Map<String, Double> THERMAL_POWER = new LinkedHashMap<>();

    public static void resistance(String id, double v) { RESISTANCE.put(id, v); }
    public static void resistances(String id, Object... suffixValuePairs) {
        for (int i = 0; i < suffixValuePairs.length; i += 2)
            RESISTANCE.put(id + "." + suffixValuePairs[i], ((Number) suffixValuePairs[i + 1]).doubleValue());
    }
    public static void impact(String id, double v) { IMPACT.put(id, v); }
    public static void capacity(String id, double v) { CAPACITY.put(id, v); }
    public static void maxPower(String id, double power, double mass) { THERMAL_POWER.put(id, power); THERMAL_MASS.put(id, mass); }

    public static void load(Configuration cfg) {
        load(cfg, "server.resistance-v3", "[in Ohms] Configure the individual resistances of electrical blocks", RESISTANCE);
        load(cfg, "server.kinetics.stressValues.impact", "[in Stress Units] stress impact of mechanical blocks", IMPACT);
        load(cfg, "server.kinetics.stressValues.capacity", "[in Stress Units] stress capacity of sources", CAPACITY);
        load(cfg, "server.thermal-v1.mass", "Energy needed to raise the temperature of the device", THERMAL_MASS);
        load(cfg, "server.thermal-v1.power", "[in Watts] maximum power dissipated by the device", THERMAL_POWER);
    }

    private static void load(Configuration cfg, String cat, String comment, Map<String, Double> map) {
        cfg.setCategoryComment(cat, comment);
        for (Map.Entry<String, Double> e : map.entrySet())
            e.setValue(cfg.get(cat, e.getKey(), e.getValue()).getDouble());
    }

    private static String id(Block b) { return b.getRegistryName().getPath(); }

    private static double need(Map<String, Double> m, String k, String what) {
        Double v = m.get(k);
        if (v == null) throw new IllegalArgumentException(what + " not configured for " + k);
        return v;
    }

    public static float resistance(Block b) { return (float) need(RESISTANCE, id(b), "Resistance"); }
    public static float resistance(Block b, String suffix) { return (float) need(RESISTANCE, id(b) + "." + suffix, "Resistance"); }
    public static float impact(Block b) { Double v = IMPACT.get(id(b)); return v == null ? 0 : v.floatValue(); }
    public static float capacity(Block b) { Double v = CAPACITY.get(id(b)); return v == null ? 0 : v.floatValue(); }
    public static float thermalPower(Block b) { return (float) need(THERMAL_POWER, id(b), "Thermal power"); }
    public static float thermalMass(Block b) { return (float) need(THERMAL_MASS, id(b), "Thermal mass"); }
    public static boolean hasThermal(Block b) { return THERMAL_POWER.containsKey(id(b)); }
}
