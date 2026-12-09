package org.patryk3211.powergrid.base;

import net.minecraft.nbt.NBTTagCompound;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** The behaviour list of a smart tile; shared by the plain and the kinetic base classes. */
public final class BehaviourHolder {
    private final List<BlockEntityBehaviour> list = new ArrayList<>();
    private final Map<BehaviourType<?>, BlockEntityBehaviour> byType = new IdentityHashMap<>();

    public void add(BlockEntityBehaviour b) { list.add(b); byType.put(b.getType(), b); }
    public void addAll(List<BlockEntityBehaviour> bs) { bs.forEach(this::add); }

    @SuppressWarnings("unchecked")
    public <T extends BlockEntityBehaviour> T get(BehaviourType<T> type) { return (T) byType.get(type); }

    public List<BlockEntityBehaviour> all() { return list; }

    public void initialize() { for (BlockEntityBehaviour b : new ArrayList<>(list)) b.initialize(); }
    public void tick() { for (int i = 0; i < list.size(); i++) list.get(i).tick(); }
    public void lazyTick() { for (int i = 0; i < list.size(); i++) list.get(i).lazyTick(); }
    public void read(NBTTagCompound nbt, boolean client) { for (BlockEntityBehaviour b : list) b.read(nbt, client); }
    public void write(NBTTagCompound nbt, boolean client) { for (BlockEntityBehaviour b : list) b.write(nbt, client); }
    public void unload() { for (BlockEntityBehaviour b : list) b.unload(); }
    public void remove() { for (BlockEntityBehaviour b : list) b.remove(); }
    public void destroy() { for (BlockEntityBehaviour b : list) b.destroy(); }
}
