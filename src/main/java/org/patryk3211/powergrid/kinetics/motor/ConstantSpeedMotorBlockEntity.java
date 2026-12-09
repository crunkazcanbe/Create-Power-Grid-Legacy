/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.motor;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.ScrollValueBehaviour;
import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.utility.Lang;

import java.util.List;

import static org.patryk3211.powergrid.kinetics.base.KineticsUtil.*;

/**
 * Constant speed motor: turns at the set speed (value box, 1..256 RPM) and turns the electrical power into stress
 * capacity instead (capacity = SU from power / set speed); below 64 SU it stops.
 */
public class ConstantSpeedMotorBlockEntity extends ElectricMotorBlockEntity {
    private ScrollValueBehaviour scrollValue;
    protected float generatedSU = 0;

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        scrollValue = new ScrollValueBehaviour(Lang.translateDirect("devices.motor.speed"), this);
        scrollValue.between(1, maxRPM());
        scrollValue.setValueSilently(16);
        scrollValue.unit("generic.unit.rpm");
        scrollValue.onFace((be, dir) -> {
            EnumFacing facing = facing();
            if(facing.getAxis() == EnumFacing.Axis.Y)
                return dir.getAxis() == EnumFacing.Axis.Z;
            return dir == EnumFacing.UP;
        });
        scrollValue.withCallback(i -> { if(world != null && !world.isRemote && ticked) updateGeneratedRotation(); });
        behaviours.add(scrollValue);
    }

    @Override
    protected void read(NBTTagCompound compound, boolean clientPacket) {
        super.read(compound, clientPacket);
        generatedSU = compound.getFloat("GeneratedStress");
    }

    @Override
    protected void write(NBTTagCompound compound, boolean clientPacket) {
        super.write(compound, clientPacket);
        compound.setFloat("GeneratedStress", generatedSU);
    }

    @Override
    public void tickLazy() {
        // skip the plain motor's speed update; this motor converts power into stress units
        behaviours().lazyTick();
        if(world == null) return;
        var newSpeed = (int) (avgSpeed / AVERAGING_TICKS);
        avgSpeed = 0;
        if(!world.isRemote || isVirtual()) {
            if(newSpeed > maxRPM()) newSpeed = maxRPM();
            if(newSpeed < -maxRPM()) newSpeed = -maxRPM();
            newSpeed *= (int) BlockValues.capacity(getBlockType());
            if(newSpeed != generatedSU) {
                generatedSU = newSpeed;
                updateGeneratedRotation();
            }
        }
    }

    @Override
    public float getGeneratedSpeed() {
        if(Math.abs(generatedSU) < 64 || scrollValue == null)
            return 0;
        return convertToDirection(scrollValue.getValue() * (generatedSU < 0 ? -1 : 1), facing());
    }

    @Override
    public float calculateCapacity() {
        if(Math.abs(generatedSU) < 64 || scrollValue == null)
            return lastCapacityProvided = 0;
        return lastCapacityProvided = Math.abs(generatedSU) / scrollValue.getValue();
    }
}
