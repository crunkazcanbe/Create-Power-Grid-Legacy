/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.sparkgap;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.ScrollValueBehaviour;
import org.patryk3211.powergrid.collections.ModdedSoundEvents;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.utility.Lang;

import java.util.List;

/**
 * Breaks down (conducts) above the set voltage (1000 + 500 per step) and keeps arcing until the current falls under
 * 0.5 + 0.25 per step amps.
 */
public class SparkGapBlockEntity extends ElectricBlockEntity {
    private SwitchedWire plasmaChannel;
    public ScrollValueBehaviour setting;
    private boolean wasSparking;
    private int soundCooldown;

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        setting = new ScrollValueBehaviour(Lang.translateDirect("devices.spark_gap.voltage"), this)
                .between(0, 18)
                .withFormatter(i -> Integer.toString(i * 500 + 1000))
                .unit("generic.unit.volt")
                .onFace((be, dir) -> dir == EnumFacing.UP);
        behaviours.add(setting);
    }

    public int getVoltage() { return setting.getValue() * 500 + 1000; }
    public float getCurrent() { return setting.getValue() * 0.25f + 0.5f; }

    @Override
    public void electricalTick() {
        if(!plasmaChannel.getState() && Math.abs(plasmaChannel.potentialDifference()) > getVoltage()) {
            plasmaChannel.setState(true);
            notifyUpdate();
        } else if(plasmaChannel.getState() && Math.abs(plasmaChannel.current()) < getCurrent()) {
            plasmaChannel.setState(false);
            notifyUpdate();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if(!world.isRemote || plasmaChannel == null)
            return;
        boolean sparking = plasmaChannel.getState();
        if(sparking) {
            var r = world.rand;
            if(r.nextInt(3) == 0)
                world.spawnParticle(EnumParticleTypes.FIREWORKS_SPARK, pos.getX() + .5 + (r.nextFloat() - .5) * .2, pos.getY() + .4,
                        pos.getZ() + .5 + (r.nextFloat() - .5) * .2, (r.nextFloat() - .5) * .05, .02, (r.nextFloat() - .5) * .05);
            if(soundCooldown-- <= 0) {
                soundCooldown = 20;
                ModdedSoundEvents.SPARK.playClient(world, pos, 0.6f, 1);
            }
        } else {
            soundCooldown = 0;
        }
        wasSparking = sparking;
    }

    public boolean isSparking() {
        return plasmaChannel != null && plasmaChannel.getState();
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        plasmaChannel.setState(tag.getBoolean("State"));
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.setBoolean("State", plasmaChannel.getState());
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        plasmaChannel = builder.connectSwitch(1, builder.terminalNode(0), builder.terminalNode(1), false);
    }
}
