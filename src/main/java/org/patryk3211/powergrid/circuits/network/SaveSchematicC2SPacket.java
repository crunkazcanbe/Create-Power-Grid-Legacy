/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.circuits.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.circuits.editor.CircuitDesignTableBlockEntity;
import org.patryk3211.powergrid.circuits.schematic.CircuitSchematic;
import org.patryk3211.powergrid.circuits.schematic.ISchematicHolder;

import javax.annotation.Nullable;

/** editor -> server: save the edited schematic, or write it to / read it from the item slots */
public class SaveSchematicC2SPacket implements IMessage {
    private BlockPos pos;
    private NBTTagCompound nbt;
    @Nullable private String name;
    private boolean load;

    public SaveSchematicC2SPacket() {}

    public SaveSchematicC2SPacket(TileEntity be, boolean load) {
        pos = be.getPos();
        this.load = load;
    }

    public SaveSchematicC2SPacket(TileEntity be, @Nullable String name, CircuitSchematic schematic) {
        pos = be.getPos();
        nbt = schematic.serializeNbt();
        this.name = name;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeLong(pos.toLong());
        buf.writeBoolean(nbt != null);
        if(nbt != null) {
            ByteBufUtils.writeTag(buf, nbt);
            buf.writeBoolean(name != null);
            if(name != null) ByteBufUtils.writeUTF8String(buf, name);
        } else {
            buf.writeBoolean(load);
        }
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        pos = BlockPos.fromLong(buf.readLong());
        if(buf.readBoolean()) {
            nbt = ByteBufUtils.readTag(buf);
            if(buf.readBoolean()) name = ByteBufUtils.readUTF8String(buf);
        } else {
            load = buf.readBoolean();
        }
    }

    public static class Handler implements IMessageHandler<SaveSchematicC2SPacket, IMessage> {
        @Override
        public IMessage onMessage(SaveSchematicC2SPacket msg, MessageContext ctx) {
            var player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                if(player.getDistanceSq(msg.pos) > 100) return;
                var be = player.world.getTileEntity(msg.pos);
                if(be instanceof CircuitDesignTableBlockEntity table) {
                    if(msg.nbt != null) {
                        table.getSchematic().deserializeNbt(msg.nbt);
                        table.setSchematicName(msg.name);
                        table.notifyUpdate();
                        // Saved successfully: back to the main table screen
                        player.openGui(PowerGrid.instance, CircuitDesignTableBlockEntity.GUI_MAIN, player.world, msg.pos.getX(), msg.pos.getY(), msg.pos.getZ());
                    } else if(msg.load) {
                        table.readFromItem();
                    } else {
                        table.writeToItem(player.isCreative());
                    }
                } else if(be instanceof ISchematicHolder holder) {
                    if(player.isCreative() && msg.nbt != null) {
                        var schematic = CircuitSchematic.fromNbt(msg.nbt);
                        if(schematic != null && msg.name != null) schematic.setName(msg.name);
                        holder.setSchematic(schematic);
                    }
                }
            });
            return null;
        }
    }
}
