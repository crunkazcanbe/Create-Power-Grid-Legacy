package org.patryk3211.powergrid.base;

import com.melonstudios.melonlib.network.TrackedByteBuf;
import io.netty.buffer.ByteBuf;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import nl.melonstudios.create.tileentity.TileEntityKineticGeneratorBase;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.List;

/**
 * Kinetic (Create Legacy+) tile with Create-style behaviours. Extends the generator base so it can both use rotation
 * (getSpeed) and make it (getGeneratedSpeed != 0), like Create's GeneratingKineticBlockEntity.
 */
public abstract class SmartKineticBlockEntity extends TileEntityKineticGeneratorBase implements ISmartTile {
    protected final SmartTileHelper smart = new SmartTileHelper(this, this::addBehaviours, this::read);
    private boolean unloaded;
    /** false until the first tick: value callbacks fired while loading must not touch the kinetic network yet */
    protected boolean ticked;

    protected SmartKineticBlockEntity() {
        setTickRateLazy(10);
    }

    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public BehaviourHolder behaviours() { return smart.holder(); }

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
        super.tick();
        behaviours().tick();
        ticked = true;
    }

    @Override
    public void tickLazy() {
        super.tickLazy();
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
        super.writePacket(buf);
        NBTTagCompound t = new NBTTagCompound();
        if (smart.beginWrite(t, true)) write(t, true);
        SmartTileHelper.writeNbt(buf, t);
    }

    @Override
    public void readPacket(ByteBuf buf) throws IOException {
        super.readPacket(buf);
        NBTTagCompound t = SmartTileHelper.readNbt(buf);
        if (smart.beginRead(t, true)) read(t, true);
    }

    @Override
    public void sendData() { sync(); }

    @Override
    public boolean shouldRefresh(World world, BlockPos pos, IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }
}
