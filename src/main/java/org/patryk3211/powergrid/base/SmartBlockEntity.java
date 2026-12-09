package org.patryk3211.powergrid.base;

import com.melonstudios.melonlib.network.TrackedByteBuf;
import io.netty.buffer.ByteBuf;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import nl.melonstudios.create.tileentity.TileEntityOptimizedBase;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.List;

/**
 * 1.12 stand-in for Create's SmartBlockEntity on top of Create Legacy+'s TileEntityOptimizedBase: behaviours, lazy tick
 * (every 10 ticks), read/write with a clientPacket flag, sendData().
 */
public abstract class SmartBlockEntity extends TileEntityOptimizedBase implements ISmartTile {
    protected final SmartTileHelper smart = new SmartTileHelper(this, this::addBehaviours, this::read);
    private boolean unloaded;

    protected SmartBlockEntity() {
        setTickRateLazy(10);
    }

    /** create the behaviours (world, pos and block state are available here) */
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public BehaviourHolder behaviours() { return smart.holder(); }

    /** the block state, or null while the chunk is still loading */
    @Nullable
    public IBlockState getBlockState() { return smart.state(); }

    public World getLevel() { return world; }
    public BlockPos getBlockPos() { return pos; }

    @Override
    public void initialize() {
        behaviours().initialize();
        super.initialize();
    }

    @Override
    public void initializeClient() {
        behaviours().initialize();
        super.initializeClient();
    }

    @Override
    public void tick() {
        behaviours().tick();
    }

    @Override
    public void tickLazy() {
        behaviours().lazyTick();
    }

    @Override
    public void onChunkUnload() {
        super.onChunkUnload();
        unloaded = true;
        if (smart.created()) behaviours().unload();
    }

    @Override
    public void remove() {
        super.remove();
        if (smart.created()) behaviours().remove();
    }

    public boolean isUnloaded() { return unloaded; }

    /** Create style data hooks: overrides call super first (that reads / writes the behaviours). Only called once behaviours exist. */
    protected void write(NBTTagCompound tag, boolean clientPacket) { behaviours().write(tag, clientPacket); }
    protected void read(NBTTagCompound tag, boolean clientPacket) { behaviours().read(tag, clientPacket); }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        super.writeToNBT(compound);
        if (smart.beginWrite(compound, false)) write(compound, false);
        return compound;
    }

    @Override
    public void readFromNBT(NBTTagCompound compound) {
        super.readFromNBT(compound);
        if (smart.beginRead(compound, false)) read(compound, false);
    }

    @Override
    public void writePacket(TrackedByteBuf buf) throws IOException {
        NBTTagCompound t = new NBTTagCompound();
        if (smart.beginWrite(t, true)) write(t, true);
        SmartTileHelper.writeNbt(buf, t);
    }

    @Override
    public void readPacket(ByteBuf buf) throws IOException {
        NBTTagCompound t = SmartTileHelper.readNbt(buf);
        if (smart.beginRead(t, true)) read(t, true);
    }

    @Override
    public void sendData() { sync(); }

    @Override
    public boolean shouldRefresh(World world, BlockPos pos, IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }

    public void notifyUpdate() { markDirty(); sendData(); }
}
