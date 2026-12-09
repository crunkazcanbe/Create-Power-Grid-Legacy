package org.patryk3211.powergrid.config;

import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Stand-in for catnip's ConfigBase (Create 6 config API) on a Forge 1.12 {@link Configuration}: the same b()/i()/f()/e()/nested()
 * declarations, values read once on load (and on reload) into plain fields.
 */
public abstract class ConfigBase {
    protected final List<CValue<?>> values = new ArrayList<>();
    protected final List<ConfigBase> children = new ArrayList<>();
    protected String comment = "";
    protected int depth;

    public abstract String getName();

    public void registerAll(Configuration cfg, String parent) {
        String cat = parent == null ? getName() : parent + "." + getName();
        cfg.setCategoryComment(cat, comment);
        for (CValue<?> v : values) v.load(cfg, cat);
        for (ConfigBase c : children) c.registerAll(cfg, cat);
    }

    public void onLoad() { for (ConfigBase c : children) c.onLoad(); }
    public void onReload() { for (ConfigBase c : children) c.onReload(); }

    protected <T extends ConfigBase> T nested(int depth, Supplier<T> constructor, String... comment) {
        T c = constructor.get();
        c.depth = depth;
        c.comment = String.join(" ", comment);
        children.add(c);
        return c;
    }

    protected ConfigBool b(boolean current, String name, String... comment) { return add(new ConfigBool(name, current, comment)); }
    protected ConfigInt i(int current, String name, String... comment) { return add(new ConfigInt(name, current, Integer.MIN_VALUE, Integer.MAX_VALUE, comment)); }
    protected ConfigInt i(int current, int min, String name, String... comment) { return add(new ConfigInt(name, current, min, Integer.MAX_VALUE, comment)); }
    protected ConfigInt i(int current, int min, int max, String name, String... comment) { return add(new ConfigInt(name, current, min, max, comment)); }
    protected ConfigFloat f(float current, String name, String... comment) { return add(new ConfigFloat(name, current, -Float.MAX_VALUE, Float.MAX_VALUE, comment)); }
    protected ConfigFloat f(float current, float min, String name, String... comment) { return add(new ConfigFloat(name, current, min, Float.MAX_VALUE, comment)); }
    protected ConfigFloat f(float current, float min, float max, String name, String... comment) { return add(new ConfigFloat(name, current, min, max, comment)); }
    protected <E extends Enum<E>> ConfigEnum<E> e(E current, String name, String... comment) { return add(new ConfigEnum<>(name, current, comment)); }

    private <V extends CValue<?>> V add(V v) { values.add(v); return v; }

    public abstract static class CValue<T> {
        public final String name; protected final String comment; protected T value; protected final T def;
        protected Property prop;
        CValue(String name, T def, String[] comment) { this.name = name; this.def = def; this.value = def; this.comment = String.join(" ", comment); }
        public T get() { return value; }
        public void set(T v) { value = v; store(); }
        abstract void load(Configuration cfg, String cat);
        abstract void store();
    }

    public static class ConfigBool extends CValue<Boolean> {
        ConfigBool(String n, boolean d, String[] c) { super(n, d, c); }
        void load(Configuration cfg, String cat) { prop = cfg.get(cat, name, def, comment); value = prop.getBoolean(); }
        void store() { if (prop != null) prop.set(value); }
        public boolean isTrue() { return value; }
    }

    public static class ConfigInt extends CValue<Integer> {
        final int min, max;
        ConfigInt(String n, int d, int min, int max, String[] c) { super(n, d, c); this.min = min; this.max = max; }
        void load(Configuration cfg, String cat) { prop = cfg.get(cat, name, def, comment, min, max); value = Math.max(min, Math.min(max, prop.getInt())); }
        void store() { if (prop != null) prop.set(value); }
    }

    public static class ConfigFloat extends CValue<Double> {
        final double min, max;
        ConfigFloat(String n, float d, float min, float max, String[] c) { super(n, (double) d, c); this.min = min; this.max = max; }
        void load(Configuration cfg, String cat) { prop = cfg.get(cat, name, def, comment, min, max); value = Math.max(min, Math.min(max, prop.getDouble())); }
        void store() { if (prop != null) prop.set(value); }
        public float getF() { return value.floatValue(); }
    }

    public static class ConfigEnum<E extends Enum<E>> extends CValue<E> {
        ConfigEnum(String n, E d, String[] c) { super(n, d, c); }
        void load(Configuration cfg, String cat) {
            prop = cfg.get(cat, name, def.name(), comment);
            try { value = Enum.valueOf(def.getDeclaringClass(), prop.getString()); } catch (Exception e) { value = def; }
        }
        void store() { if (prop != null) prop.set(value.name()); }
    }
}
