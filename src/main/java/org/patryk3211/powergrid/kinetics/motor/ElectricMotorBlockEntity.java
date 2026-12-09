/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.motor;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.electricity.base.ElectricKineticBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.utility.Mth;

import javax.annotation.Nullable;

import static org.patryk3211.powergrid.kinetics.base.KineticsUtil.*;

/** Electric motor: speed follows the electrical power through its coil (P = V^2 / R, speed = P / torque). */
public class ElectricMotorBlockEntity extends ElectricKineticBlockEntity {
    protected ElectricWire coil;
    protected float generatedSpeed = 0;
    protected float avgSpeed;
    protected float load;

    public ElectricMotorBlockEntity() {
        setTickRateLazy(AVERAGING_TICKS - 1);
    }

    public float torque() {
        return BlockValues.capacity(getBlockType()) * torqueForStress();
    }

    @Override
    public void updateFromNetwork(float maxStress, float currentStress, int networkSize) {
        super.updateFromNetwork(maxStress, currentStress, networkSize);
        if(coil != null && ModdedConfigs.server().electricity.motorDynamicResistance.get()) {
            final float minLoad = ModdedConfigs.server().electricity.motorMinimumLoad.getF();
            if(maxStress != 0) {
                load = Mth.clamp(currentStress / maxStress, minLoad, 1.0f);
            } else {
                load = minLoad;
            }
            coil.setResistance(resistance() / load);
        }
    }

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        var maxPower = maxRPM() * torque() / CONVERSION_CONSTANT;
        return ThermalBehaviour.simple(this, 3.5f, ThermalBehaviour.dissipationFactor(maxPower, 150));
    }

    @Override
    protected void read(NBTTagCompound compound, boolean clientPacket) {
        super.read(compound, clientPacket);
        generatedSpeed = compound.getFloat("GeneratedSpeed");
    }

    @Override
    protected void write(NBTTagCompound compound, boolean clientPacket) {
        super.write(compound, clientPacket);
        compound.setFloat("GeneratedSpeed", generatedSpeed);
    }

    @Override
    public void tickLazy() {
        super.tickLazy();
        if(world == null) return;
        var newSpeed = (int) (avgSpeed / AVERAGING_TICKS);
        avgSpeed = 0;
        if(!world.isRemote || isVirtual()) {
            if(newSpeed > maxRPM()) newSpeed = maxRPM();
            if(newSpeed < -maxRPM()) newSpeed = -maxRPM();
            if(newSpeed != generatedSpeed) {
                generatedSpeed = newSpeed;
                updateGeneratedRotation();
            }
        }
    }

    @Override
    public void electricalTick() {
        if(coil == null) return;
        applyPower(coil);
        var V = coil.potentialDifference();
        avgSpeed += (float) (calculateSpeed(V * V / resistance(), torque()) * Math.signum(coil.current()));
    }

    @Override
    public void applyNewSpeed(float prevSpeed, float speed) {
        super.applyNewSpeed(prevSpeed, speed);
        if(Math.signum(prevSpeed) == Math.signum(speed))
            undoFlicker(this);
    }

    protected EnumFacing facing() {
        var s = getBlockState();
        return s == null || !(s.getBlock() instanceof ElectricMotorBlock) ? EnumFacing.NORTH : s.getValue(ElectricMotorBlock.FACING);
    }

    @Override
    public float getGeneratedSpeed() {
        return convertToDirection(generatedSpeed, facing());
    }

    @Override
    public float calculateImpact() {
        return lastStressApplied = 0;
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        coil = builder.connect(resistance(), builder.terminalNode(0), builder.terminalNode(1));
    }

    public float getLoad() { return load; }
}
