package org.patryk3211.powergrid.base;

import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import javax.annotation.Nullable;

/** 1.12 stand-in for Create's BlockEntityBehaviour: a piece of tile entity logic with the same lifecycle hooks. */
public abstract class BlockEntityBehaviour {
    public final ISmartTile blockEntity;

    protected BlockEntityBehaviour(ISmartTile be) { this.blockEntity = be; }

    public abstract BehaviourType<?> getType();

    public void initialize() {}
    public void tick() {}
    public void lazyTick() {}
    public void read(NBTTagCompound nbt, boolean clientPacket) {}
    public void write(NBTTagCompound nbt, boolean clientPacket) {}
    /** chunk unloaded */
    public void unload() {}
    /** block removed (broken / replaced) */
    public void remove() {}
    /** block broken by a player / explosion: drop contents */
    public void destroy() {}

    public World getWorld() { return blockEntity.self().getWorld(); }
    public BlockPos getPos() { return blockEntity.self().getPos(); }
    public IBlockState getBlockState() { return getWorld().getBlockState(getPos()); }

    @Nullable
    public static <T extends BlockEntityBehaviour> T get(IBlockAccess world, BlockPos pos, BehaviourType<T> type) {
        if (world == null) return null;
        TileEntity te = world.getTileEntity(pos);
        return te instanceof ISmartTile ? ((ISmartTile) te).getBehaviour(type) : null;
    }

    @Nullable
    public static <T extends BlockEntityBehaviour> T get(@Nullable TileEntity te, BehaviourType<T> type) {
        return te instanceof ISmartTile ? ((ISmartTile) te).getBehaviour(type) : null;
    }
}
