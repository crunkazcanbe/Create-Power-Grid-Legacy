package org.patryk3211.powergrid.electricity.wire;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.util.Constants;

import java.util.ArrayList;
import java.util.List;

/** The hanging wires of one dimension (data/powergrid_wires.dat). */
public class WireData extends WorldSavedData {
    public static final String NAME = "powergrid_wires";
    public final List<WireConnection> wires = new ArrayList<>();
    public long nextId = 1;

    public WireData() { super(NAME); }
    public WireData(String name) { super(name); }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        wires.clear();
        nextId = Math.max(1, nbt.getLong("NextId"));
        NBTTagList l = nbt.getTagList("Wires", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < l.tagCount(); i++) {
            WireConnection w = WireConnection.read(l.getCompoundTagAt(i));
            wires.add(w);
            nextId = Math.max(nextId, w.id + 1);
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        NBTTagList l = new NBTTagList();
        for (WireConnection w : wires) l.appendTag(w.write());
        nbt.setTag("Wires", l);
        nbt.setLong("NextId", nextId);
        return nbt;
    }
}
