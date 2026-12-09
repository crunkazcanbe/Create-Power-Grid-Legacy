package org.patryk3211.powergrid.electricity.wire;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.electricity.sim.node.OwnedFloatingNode;

import javax.annotation.Nullable;

/** Something a wire can end on (a block terminal, a circuit board pad). */
public interface IWireEndpoint {
    /** the node behind the endpoint, null while its block is not loaded */
    @Nullable
    OwnedFloatingNode getNode(World world);

    void joinNetwork(World world, ElectricalNetwork network);

    Vec3d getExactPosition(World world);

    boolean isValid(World world);

    NBTTagCompound serialize();

    @Nullable
    static IWireEndpoint deserialize(NBTTagCompound nbt) {
        String type = nbt.getString("Type");
        if (type.isEmpty() || type.equals("block")) return BlockWireEndpoint.read(nbt);
        return null;
    }
}
