package org.patryk3211.powergrid.electricity.wire;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.electricity.sim.node.OwnedFloatingNode;

import javax.annotation.Nullable;
import java.util.Objects;

/** Terminal {@code terminal} of the electric block at {@code pos}. */
public final class BlockWireEndpoint implements IWireEndpoint {
    private final BlockPos pos;
    private final int terminal;

    public BlockWireEndpoint(BlockPos pos, int terminal) {
        this.pos = pos.toImmutable();
        this.terminal = terminal;
    }

    public BlockPos getPos() { return pos; }
    public int getTerminal() { return terminal; }

    public static BlockWireEndpoint read(NBTTagCompound nbt) {
        int[] p = nbt.getIntArray("Pos");
        return new BlockWireEndpoint(new BlockPos(p[0], p[1], p[2]), nbt.getInteger("Terminal"));
    }

    @Override
    public NBTTagCompound serialize() {
        NBTTagCompound t = new NBTTagCompound();
        t.setString("Type", "block");
        t.setIntArray("Pos", new int[]{pos.getX(), pos.getY(), pos.getZ()});
        t.setInteger("Terminal", terminal);
        return t;
    }

    @Nullable
    public ElectricBehaviour getElectricBehaviour(World world) {
        if (!world.isBlockLoaded(pos, false)) return null;
        // multi-block devices (HV switch, medium transformer, ...) redirect to the part that holds the behaviour
        var state = world.getBlockState(pos);
        if (state.getBlock() instanceof IElectric electric) return electric.getBehaviour(world, pos, state);
        return BlockEntityBehaviour.get(world, pos, ElectricBehaviour.TYPE);
    }

    @Nullable
    @Override
    public OwnedFloatingNode getNode(World world) {
        ElectricBehaviour b = getElectricBehaviour(world);
        if (b == null) return GlobalElectricNetworks.getWorldNetworks(world).globalExternalNodes.get(this);
        return b.getTerminal(terminal);
    }

    @Override
    public void joinNetwork(World world, ElectricalNetwork network) {
        ElectricBehaviour b = getElectricBehaviour(world);
        if (b == null) {
            OwnedFloatingNode node = GlobalElectricNetworks.getWorldNetworks(world).globalExternalNodes.get(this);
            if (node != null) network.addNode(node);
            return;
        }
        b.joinNetwork(network, terminal);
    }

    @Override
    public boolean isValid(World world) {
        ElectricBehaviour b = getElectricBehaviour(world);
        return b != null && b.hasTerminal(terminal);
    }

    /**
     * the block here is loaded but has no wire terminals at all any more (0.1.0 hung wires on windings / the pump; like
     * upstream those now go through a Device Connector) - such a wire is taken down
     */
    public boolean lostTerminal(World world) {
        if(!world.isBlockLoaded(pos, false))
            return false;
        var electric = IElectric.getAt(world, pos);
        return electric != null && electric.terminalCount() == 0;
    }

    @Override
    public Vec3d getExactPosition(World world) {
        return IElectric.getTerminalPos(world, pos, terminal);
    }

    @Override
    public boolean equals(Object o) {
        return o == this || o instanceof BlockWireEndpoint && ((BlockWireEndpoint) o).pos.equals(pos) && ((BlockWireEndpoint) o).terminal == terminal;
    }

    @Override
    public int hashCode() { return Objects.hash(pos, terminal); }

    @Override
    public String toString() { return String.format("Block(pos=%s, n=%d)", pos, terminal); }
}
