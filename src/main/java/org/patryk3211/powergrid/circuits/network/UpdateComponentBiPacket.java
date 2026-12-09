/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.circuits.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlockEntity;
import org.patryk3211.powergrid.circuits.components.properties.ComponentProperty;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;

/** a component property changed (client clicks a switch / server broadcasts the new value) */
public class UpdateComponentBiPacket implements IMessage {
    private BlockPos pos;
    private int componentId;
    private ResourceLocation propertyId;
    private NBTTagCompound propertyValue;

    public UpdateComponentBiPacket() {}

    public UpdateComponentBiPacket(CircuitBoardBlockEntity be, PlacedComponent component, ComponentProperty<?> property) {
        this(be, component, property.id());
    }

    public UpdateComponentBiPacket(CircuitBoardBlockEntity be, PlacedComponent component, ResourceLocation propertyId) {
        pos = be.getPos();
        componentId = be.getSchematic().getId(component);
        this.propertyId = propertyId;
        propertyValue = new NBTTagCompound();
        component.getEntry(propertyId).write(propertyValue);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        pos = BlockPos.fromLong(buf.readLong());
        componentId = buf.readInt();
        propertyId = new ResourceLocation(ByteBufUtils.readUTF8String(buf));
        propertyValue = ByteBufUtils.readTag(buf);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeLong(pos.toLong());
        buf.writeInt(componentId);
        ByteBufUtils.writeUTF8String(buf, propertyId.toString());
        ByteBufUtils.writeTag(buf, propertyValue);
    }

    void handle(World world) {
        if (world == null || !world.isBlockLoaded(pos)) return;
        var te = world.getTileEntity(pos);
        if (!(te instanceof CircuitBoardBlockEntity circuit) || circuit.getSchematic() == null) return;
        var comps = circuit.getSchematic().components();
        if (componentId < 0 || componentId >= comps.size()) return;
        var placed = comps.get(componentId);
        var entry = placed.getEntry(propertyId);
        entry.read(propertyValue);
        placed.stateUpdated();
        if (!world.isRemote)
            placed.notifyClients(propertyId);
    }

    /** same data server -> client (separate class so each side has its own discriminator) */
    public static class ToClient extends UpdateComponentBiPacket {
        public ToClient() {}
        public ToClient(CircuitBoardBlockEntity be, PlacedComponent component, ResourceLocation propertyId) { super(be, component, propertyId); }
    }

    public static class ClientHandler implements IMessageHandler<ToClient, IMessage> {
        @Override
        public IMessage onMessage(ToClient msg, MessageContext ctx) {
            PowerGrid.proxy.scheduleClient(() -> msg.handle(PowerGrid.proxy.clientWorld()));
            return null;
        }
    }

    public static class Handler implements IMessageHandler<UpdateComponentBiPacket, IMessage> {
        @Override
        public IMessage onMessage(UpdateComponentBiPacket msg, MessageContext ctx) {
            var player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                if (player.getDistanceSq(msg.pos) > 64) return;
                msg.handle(player.world);
            });
            return null;
        }
    }
}
