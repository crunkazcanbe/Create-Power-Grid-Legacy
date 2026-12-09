package org.patryk3211.powergrid.base;

import com.melonstudios.melonlib.network.TrackedByteBuf;
import io.netty.buffer.ByteBuf;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fml.common.network.ByteBufUtils;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Behaviour plumbing shared by {@link SmartBlockEntity} and {@link SmartKineticBlockEntity}. Behaviours are created lazily
 * once the tile has a world, a position and a loaded chunk (1.12 tiles are constructed without them); NBT read before that
 * is kept and applied right after creation.
 */
public final class SmartTileHelper {
    private final TileEntity te;
    private final Consumer<List<BlockEntityBehaviour>> factory;
    private final java.util.function.BiConsumer<NBTTagCompound, Boolean> replay;
    private BehaviourHolder holder;
    private NBTTagCompound pending;
    private boolean pendingClient;
    private boolean creating;

    public SmartTileHelper(TileEntity te, Consumer<List<BlockEntityBehaviour>> factory, java.util.function.BiConsumer<NBTTagCompound, Boolean> replay) {
        this.te = te;
        this.factory = factory;
        this.replay = replay;
    }

    public boolean ready() {
        return te.getWorld() != null && te.getPos() != null && te.getWorld().isBlockLoaded(te.getPos(), false);
    }

    /** the behaviours, created now if possible; an empty holder (not stored) while the tile is not placed yet */
    public BehaviourHolder holder() {
        if (holder != null) return holder;
        if (creating || !ready()) return EMPTY;
        creating = true;
        try {
            List<BlockEntityBehaviour> list = new ArrayList<>();
            factory.accept(list);
            BehaviourHolder h = new BehaviourHolder();
            h.addAll(list);
            holder = h;
            if (pending != null) {
                NBTTagCompound p = pending;
                pending = null;
                replay.accept(p, pendingClient);
            }
        } finally {
            creating = false;
        }
        return holder;
    }

    public boolean created() { return holder != null; }

    private static final BehaviourHolder EMPTY = new BehaviourHolder();

    /** true = the tile may read now (behaviours exist); false = kept for later, read() will be replayed on creation */
    public boolean beginRead(NBTTagCompound nbt, boolean client) {
        if (holder == null) holder();
        if (holder == null) { pending = nbt.copy(); pendingClient = client; return false; }
        return true;
    }

    /** true = the tile may write now; false = it was never placed, the kept NBT was copied over instead */
    public boolean beginWrite(NBTTagCompound nbt, boolean client) {
        if (holder != null) return true;
        if (pending != null && !client)
            for (String k : pending.getKeySet()) if (!nbt.hasKey(k)) nbt.setTag(k, pending.getTag(k).copy());
        return false;
    }

    @Nullable
    public IBlockState state() {
        return ready() ? te.getWorld().getBlockState(te.getPos()) : null;
    }

    public static void writeNbt(TrackedByteBuf buf, NBTTagCompound nbt) { ByteBuf tmp = io.netty.buffer.Unpooled.buffer(); ByteBufUtils.writeTag(tmp, nbt); buf.writeBytes(tmp); }
    public static NBTTagCompound readNbt(ByteBuf buf) { NBTTagCompound t = ByteBufUtils.readTag(buf); return t == null ? new NBTTagCompound() : t; }

}
