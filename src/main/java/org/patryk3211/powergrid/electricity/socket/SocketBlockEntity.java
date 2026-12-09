/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.socket;

import net.minecraft.nbt.NBTTagCompound;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.Rotation4ElectricBlock;

public class SocketBlockEntity extends ElectricBlockEntity implements Rotation4ElectricBlock.IRotation4Holder {
    private int rotation;

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
    }

    @Override public int getRotation4() { return rotation; }

    @Override
    public void setRotation4(int rotation) {
        this.rotation = rotation & 3;
        markDirty();
        sendData();
        if(world != null)
            world.markBlockRangeForRenderUpdate(pos, pos);
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        int old = rotation;
        rotation = tag.getInteger("Rotation") & 3;
        if(clientPacket && old != rotation && world != null)
            world.markBlockRangeForRenderUpdate(pos, pos);
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.setInteger("Rotation", rotation);
    }
}
