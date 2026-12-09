/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.electricswitch;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.Vec3d;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.collections.ModdedSoundEvents;
import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.base.ElectricKineticBlockEntity;
import org.patryk3211.powergrid.electricity.base.IEndpointAliases;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.utility.Mth;

import javax.annotation.Nullable;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

public class HvSwitchBlockEntity extends ElectricKineticBlockEntity implements IEndpointAliases {
    protected LinearChaser rod = new LinearChaser().startWithValue(0);
    @Nullable
    private SwitchedWire wire;

    // Only used for audio
    private int state = 1;
    private int splitCooldown;

    private boolean sparking;
    private int sparkTicks = 0;

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.fromConfig(this);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        electricBehaviour.reducedSync();
    }

    @Override
    public float calculateImpact() {
        return this.lastStressApplied = BlockValues.impact(getBlockType());
    }

    private EnumFacing cachedFacing = EnumFacing.NORTH;

    /** the facing (cached: the alias endpoints are still needed after the block is gone) */
    private EnumFacing facing() {
        var s = getBlockState();
        if(s != null && s.getBlock() instanceof HvSwitchBlock)
            cachedFacing = s.getValue(HvSwitchBlock.HORIZONTAL_FACING);
        return cachedFacing;
    }

    @Override
    public Collection<BlockWireEndpoint> aliasEndpoints(int terminal) {
        if(terminal != 1)
            return Collections.emptyList();
        return Collections.singletonList(new BlockWireEndpoint(pos.offset(facing()), 1));
    }

    @Override
    public void onSpeedChanged(float previousSpeed) {
        super.onSpeedChanged(previousSpeed);
        float speed = getSpeed();
        var facing = facing();
        if(facing == EnumFacing.NORTH || facing == EnumFacing.EAST)
            speed = -speed;
        rod.chase(speed > 0 ? 1 : 0, getChaseSpeed());
        sendData();
    }

    private float getChaseSpeed() {
        return Mth.clamp(Math.abs(getSpeed()) / 21 / 20, 0, 1);
    }

    private boolean getSwitchState() {
        return wire != null && wire.getState();
    }

    @Override
    public void initialize() {
        super.initialize();
        if(rod.getValue() == 1)
            state = 2;
        if(rod.getValue() == 0)
            state = 0;
        if(wire == null && isClosed())
            electricBehaviour.rebuildCircuit(false);
        if(wire != null) {
            wire.setState(false);
            wire.setResistance(getResistance());
            wire.setState(isClosed());
        }
    }

    private float extinguishRPM() {
        return Math.abs(wire == null ? 0 : (float) wire.current()) * ModdedConfigs.server().electricity.hvSwitchSparkExtinguishRPMFactor.getF();
    }

    private float sparkPotential() {
        float x = (1 - rod.getValue()) * 5;
        return ModdedConfigs.server().electricity.hvSwitchSparkPotentialFactor.getF() * x * x;
    }

    private static float sparkCurrent() {
        return ModdedConfigs.server().electricity.hvSwitchSparkMinimumCurrent.getF();
    }

    public boolean isSparking() {
        return sparking;
    }

    @Override
    public void tick() {
        if(!world.isRemote)
            applyPower(wire);

        super.tick();
        rod.tickChaser();

        if(sparking)
            ++sparkTicks;
        else
            sparkTicks = 0;
        if(!world.isRemote) {
            if((getSwitchState() != isClosed() && !isClosed()) || getResistance() > 5) {
                // Has disconnected.
                if(Math.abs(getSpeed()) < extinguishRPM()) {
                    sparking = true;
                }
            } else if(rod.getValue() > 0.1f && (!isClosed() || getResistance() > 5)) {
                if(wire == null) {
                    electricBehaviour.rebuildCircuit(false);
                } else {
                    // Switch open but voltage may be high enough to spark.
                    double voltage = Math.abs(wire.potentialDifference());
                    double sparkPotential = sparkPotential();
                    if(voltage > sparkPotential * 1.5f) {
                        sparking = true;
                    } else if(voltage > sparkPotential && world.rand.nextFloat() < (voltage / sparkPotential - 1)) {
                        sparking = true;
                    }
                }
            }
        }
        if(sparking) {
            if(wire == null)
                electricBehaviour.rebuildCircuit(false);
            if(wire != null) {
                float openness = 1 - rod.getValue();
                // 0.5-5 Ohms for the arc resistance
                wire.setResistance(0.5 + world.rand.nextFloat() * 4.5);
                wire.setState(true);
                if(sparkTicks >= 3 && !world.isRemote) {
                    if(isClosed() && wire.getResistance() > getResistance()) {
                        // The switch has closed with a better contact than the spark.
                        sparking = false;
                    } else if(world.rand.nextFloat() < openness * 0.9 - 0.1) {
                        // Random chance for the arc to go away.
                        sparking = false;
                    } else if(Math.abs(wire.current()) < sparkCurrent()) {
                        // Not enough current for spark to continue to exist
                        sparking = false;
                    }
                    if(!sparking) {
                        wire.setResistance(getResistance());
                        wire.setState(isClosed());
                    }
                }
            }
        } else if(!rod.settled()) {
            if(getSwitchState() != isClosed() || (wire != null && wire.getResistance() != getResistance())) {
                if(isClosed()) {
                    if(wire == null)
                        electricBehaviour.rebuildCircuit(false);
                    if(wire != null) {
                        wire.setResistance(getResistance());
                        wire.setState(isClosed());
                    }
                } else {
                    if(wire != null) {
                        wire.setState(false);
                    }
                }
                markDirty();
            }
        } else {
            if(wire != null && !wire.getState() && splitCooldown++ >= 100) {
                GlobalElectricNetworks.getWorldNetworks(world).scheduleIslandDiscovery(wire.getNetwork());
                electricBehaviour.rebuildCircuit(false);
            }
        }
        if(world.isRemote) {
            tickAudio();
            if(sparking)
                sparkParticles();
        }
        if((sparkTicks == 0) == sparking && !world.isRemote)
            sendData();
    }

    private void sparkParticles() {
        var facing = facing();
        double angle = rod.getValue() * Math.PI * 0.5;
        var r = world.rand;
        Vec3d c = new Vec3d(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5);
        var origin = c.add(facing.getXOffset() * Math.sin(angle) * 1.5, Math.cos(angle) * 1.5, facing.getZOffset() * Math.sin(angle) * 1.5)
                .add((r.nextFloat() - .5) * .2, (r.nextFloat() - .5) * .2, (r.nextFloat() - .5) * .2);
        var end = c.add(facing.getXOffset() * 1.2, -0.125, facing.getZOffset() * 1.2)
                .add((r.nextFloat() - .5) * .2, (r.nextFloat() - .5) * .2, (r.nextFloat() - .5) * .2);
        double dist = origin.distanceTo(end);
        int sparks = Math.max(1, (int) (dist / 0.2f));
        for(int i = 0; i < sparks + 1; ++i) {
            double t = (double) i / sparks;
            world.spawnParticle(EnumParticleTypes.FIREWORKS_SPARK, origin.x + (end.x - origin.x) * t, origin.y + (end.y - origin.y) * t,
                    origin.z + (end.z - origin.z) * t, 0, 0, 0);
        }
        if(sparkTicks % 6 == 0)
            world.playSound(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, ModdedSoundEvents.SPARK.getMainEvent(), SoundCategory.BLOCKS, 0.6f, 1, false);
    }

    public void tickAudio() {
        var newState = 1;
        if(rod.getValue() == 1)
            newState = 2;
        if(rod.getValue() == 0)
            newState = 0;
        if(newState != state) {
            state = newState;
            if(state == 2) {
                world.playSound(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, ModdedSoundEvents.HV_SWITCH_DISCONNECT.getMainEvent(), SoundCategory.BLOCKS, 1, 1, true);
            } else if(state == 0) {
                world.playSound(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, ModdedSoundEvents.HV_SWITCH_CONNECT.getMainEvent(), SoundCategory.BLOCKS, 1, 1, true);
            }
        }
    }

    public float getRod(float partialTicks) {
        return rod.getValue(partialTicks);
    }

    public boolean isClosed() {
        if(rod == null)
            return false;
        return rod.getValue() > 0.9f;
    }

    public float getResistance() {
        if(rod == null || !isClosed())
            return resistance();
        var x = rod.getValue();
        return -999 * x + 999 + resistance();
    }

    @Override
    protected void write(NBTTagCompound compound, boolean clientPacket) {
        super.write(compound, clientPacket);
        compound.setTag("Rod", rod.writeNBT());
        compound.setBoolean("Sparking", sparking);
    }

    @Override
    protected void read(NBTTagCompound compound, boolean clientPacket) {
        super.read(compound, clientPacket);
        rod.readNBT(compound.getCompoundTag("Rod"), false);
        if(wire == null && isClosed())
            electricBehaviour.rebuildCircuit(false);
        if(wire != null) {
            wire.setState(false);
            wire.setResistance(getResistance());
            wire.setState(isClosed());
        }
        sparking = compound.getBoolean("Sparking");
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        if(isClosed() || sparking || (rod != null && rod.getValue() > 0.1f)) {
            splitCooldown = 0;
            wire = builder.connectSwitch(getResistance(), builder.terminalNode(0), builder.terminalNode(1), isClosed());
        } else {
            wire = null;
        }
    }
}
