/*
 * Create: Power Chip by AmeliaCute (MIT) - ported to Minecraft 1.12.2 for Create: Power Grid Legacy.
 */
package xyz.amycute.powerchip;

import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import org.patryk3211.powergrid.circuits.components.properties.ComponentProperty;
import org.patryk3211.powergrid.circuits.components.properties.IntProperty;
import org.patryk3211.powergrid.circuits.components.properties.StringProperty;

import javax.annotation.Nullable;

/** Power Chip's component properties (SchematicProperty, ChipSizeProperty, SafeStringProperty). */
public final class ChipProperties {
    private ChipProperties() {}

    /** the nested schematic of a chip */
    public static class SchematicProperty extends ComponentProperty<NBTTagCompound> {
        public SchematicProperty(String namespace, String name) {
            super(namespace, name);
            hidden();
        }
        @Override public NBTTagCompound parse(String value) { throw new UnsupportedOperationException("SchematicProperty cannot be parsed from a string"); }
        @Override public String toString(NBTTagCompound value) { return "<schematic>"; }
        @Override public NBTTagCompound read(@Nullable NBTBase element) { return element instanceof NBTTagCompound c ? c.copy() : new NBTTagCompound(); }
        @Override public NBTBase write(NBTTagCompound value) { return value == null ? new NBTTagCompound() : value.copy(); }
        @Override public NBTTagCompound defaultValue() { return new NBTTagCompound(); }
    }

    /** pin count of the chip a design makes: snapped to one of ChipComponent.SIZES */
    public static class ChipSizeProperty extends IntProperty {
        public ChipSizeProperty(String namespace, String name, int defaultSize) {
            super(namespace, name, defaultSize, ChipComponent.SIZES[0], ChipComponent.SIZES[ChipComponent.SIZES.length - 1]);
        }
        @Override public Integer parse(String str) { return nearestValidSize(super.parse(str)); }
        @Override public Integer read(@Nullable NBTBase element) { return nearestValidSize(super.read(element)); }

        public static int nearestValidSize(int raw) {
            int best = ChipComponent.SIZES[0];
            for(int size : ChipComponent.SIZES)
                if(Math.abs(raw - size) < Math.abs(raw - best)) best = size;
            return best;
        }
    }

    /** a string cut to a maximum length */
    public static class SafeStringProperty extends StringProperty {
        private final int limit;
        public SafeStringProperty(String namespace, String name, int limit) {
            super(namespace, name);
            this.limit = limit;
        }
        private String cut(String v) { return v == null ? null : v.length() > limit ? v.substring(0, limit) : v; }
        @Override public String parse(String str) { return cut(super.parse(str)); }
        @Override public String read(@Nullable NBTBase element) { return cut(super.read(element)); }
    }
}
