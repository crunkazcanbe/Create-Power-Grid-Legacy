/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * the POWER level lives in the tile (blockstate has too many states for 1.12 metadata) and drives the block light.
 */
package org.patryk3211.powergrid.electricity.light.fixture;

import net.minecraft.nbt.NBTTagCompound;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;

public class LightFixtureBlockEntity extends AbstractLightFixtureBlockEntity {
    private SwitchedWire filament;
    private int powerLevel;

    public LightFixtureBlockEntity() {
        super(true);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        filament = builder.connectSwitch(1, builder.terminalNode(0), builder.terminalNode(1), false);
    }

    @Override
    public void electricalTick() {
        super.electricalTick();
        var s = getBlockState();
        if(bulbState != null && s != null)
            bulbState.runSpecialEffects(world, pos, s.getValue(LightFixtureBlock.FACING));
    }

    @Override
    public SwitchedWire getFilament() {
        return filament;
    }

    @Override
    public void setPowerLevel(int bulbPower) {
        if(bulbPower == powerLevel)
            return;
        powerLevel = bulbPower;
        markDirty();
        sendData();
        world.checkLight(pos);
    }

    @Override
    public int getPowerLevel() {
        return powerLevel;
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.setByte("Power", (byte) powerLevel);
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        int old = powerLevel;
        powerLevel = tag.getByte("Power");
        super.read(tag, clientPacket);
        if(clientPacket && old != powerLevel && world != null) {
            world.checkLight(pos);
            world.markBlockRangeForRenderUpdate(pos, pos);
        }
    }
}
