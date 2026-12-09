package org.patryk3211.powergrid.base;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.text.ITextComponent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Create's ScrollValueBehaviour ("value box") for 1.12: an integer setting with a label, range and formatter. In game the
 * player right-clicks the block's value face with an empty hand to open the settings screen (1.20: value settings board),
 * or looks at it to read the value (HUD).
 */
public class ScrollValueBehaviour extends BlockEntityBehaviour {
    public static final BehaviourType<ScrollValueBehaviour> TYPE = new BehaviourType<>("scroll_value");
    private static int counter;

    public final ITextComponent label;
    protected int min = 0, max = 15, value;
    protected Function<Integer, String> formatter = String::valueOf;
    @Nullable protected Consumer<Integer> callback;
    /** which faces show the box: (state facing info via the tile, face) */
    @Nullable protected BiPredicate<ISmartTile, EnumFacing> face;
    private final BehaviourType<ScrollValueBehaviour> type;
    protected String nbtKey = "ScrollValue";
    @Nullable protected String unit;
    protected int rows = 1;

    public ScrollValueBehaviour(ITextComponent label, ISmartTile be) {
        super(be);
        this.label = label;
        // every instance gets its own type so one tile can carry several (Create gives the 2nd one its own type too)
        this.type = new BehaviourType<>("scroll_value_" + (counter++));
    }

    public ScrollValueBehaviour between(int min, int max) { this.min = min; this.max = max; this.value = Math.max(min, Math.min(max, value)); return this; }
    public ScrollValueBehaviour withFormatter(Function<Integer, String> f) { this.formatter = f; return this; }
    public ScrollValueBehaviour withCallback(Consumer<Integer> cb) { this.callback = cb; return this; }
    public ScrollValueBehaviour onFace(BiPredicate<ISmartTile, EnumFacing> face) { this.face = face; return this; }
    public ScrollValueBehaviour nbtKey(String key) { this.nbtKey = key; return this; }
    public ScrollValueBehaviour unit(String unitKey) { this.unit = unitKey; return this; }

    public int getValue() { return value; }
    public int getMin() { return min; }
    public int getMax() { return max; }
    public String format(int v) { return formatter.apply(v); }
    public String formatValue() { return format(value); }
    @Nullable public String getUnit() { return unit; }

    public boolean showsOn(EnumFacing f) { return face == null || face.test(blockEntity, f); }

    public void setValue(int v) {
        v = Math.max(min, Math.min(max, v));
        if (v == value) return;
        value = v;
        if (callback != null) callback.accept(v);
        blockEntity.self().markDirty();
        blockEntity.sendData();
    }

    /** set without callback (loading) */
    public void setValueSilently(int v) { value = Math.max(min, Math.min(max, v)); }

    @Override
    public void initialize() {
        super.initialize();
        if (callback != null) callback.accept(value);
    }

    @Override
    public void write(NBTTagCompound nbt, boolean clientPacket) { nbt.setInteger(nbtKey, value); }

    @Override
    public void read(NBTTagCompound nbt, boolean clientPacket) {
        if (nbt.hasKey(nbtKey)) {
            int old = value;
            value = nbt.getInteger(nbtKey);
            if (old != value && callback != null && clientPacket) callback.accept(value);
        }
    }

    @Override
    public BehaviourType<?> getType() { return type; }

    public static List<ScrollValueBehaviour> all(@Nullable TileEntity te) {
        List<ScrollValueBehaviour> l = new ArrayList<>();
        if (te instanceof ISmartTile)
            for (BlockEntityBehaviour b : ((ISmartTile) te).behaviours().all())
                if (b instanceof ScrollValueBehaviour) l.add((ScrollValueBehaviour) b);
        return l;
    }
}
