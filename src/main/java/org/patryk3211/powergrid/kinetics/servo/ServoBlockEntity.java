/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.servo;

import net.minecraft.nbt.NBTTagCompound;
import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.electricity.base.ElectricKineticBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.kinetics.motor.ElectricMotorBlock;
import org.patryk3211.powergrid.utility.Mth;

import javax.annotation.Nullable;

import static org.patryk3211.powergrid.kinetics.base.KineticsUtil.*;

/**
 * Servo: the control terminal voltage (relative to negative) sets a target angle, 5 V = 360 degrees, range -5..5 V. The
 * servo turns its shaft to that angle at up to 32 RPM, limited by the power in its coil.
 * 1.12 port: Create Legacy+ has no sequence context, so the move is timed (turn for angle / angular speed ticks).
 */
public class ServoBlockEntity extends ElectricKineticBlockEntity {
    public static final float MAX_SPEED = 32.0f;

    private float generatedSpeed;
    private int currentAngle;
    private float maxSpeed;
    private int currentTarget;
    private ElectricWire coil;
    private ElectricWire control;
    private float avgSpeed;
    private int prevTarget;
    private int movingTicks;

    public ServoBlockEntity() {
        setTickRateLazy(AVERAGING_TICKS - 1);
    }

    public float torque() {
        return BlockValues.capacity(getBlockType()) * torqueForStress();
    }

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        var maxPower = MAX_SPEED * torque() / CONVERSION_CONSTANT;
        return ThermalBehaviour.simple(this, 3.5f, ThermalBehaviour.dissipationFactor(maxPower, 150));
    }

    @Override
    public void tickLazy() {
        super.tickLazy();
        if(world == null || world.isRemote)
            return;
        maxSpeed = Math.min(avgSpeed / AVERAGING_TICKS, MAX_SPEED);
        avgSpeed = 0;
        if(maxSpeed == 0 && generatedSpeed != 0) {
            generatedSpeed = 0;
            updateGeneratedRotation();
            sendData();
        }
    }

    @Override
    public void electricalTick() {
        if(coil == null) return;
        applyPower(coil);
        avgSpeed += (float) calculateSpeed(coil.power(), torque());
        // 5V is 360 degrees clock-wise. Servo has a [-5V, 5V] range
        int ctrlTarget = Math.round(Mth.clamp((float) control.potentialDifference() / 5.0f * 360.0f, -360, 360));
        if(prevTarget == ctrlTarget) {
            // Commit to the move.
            currentTarget = ctrlTarget;
        }
        prevTarget = ctrlTarget;
    }

    @Override
    public void tick() {
        super.tick();
        if(world.isRemote && !isVirtual())
            return;
        int rotation = currentTarget - currentAngle;
        if(movingTicks > 0) {
            if(--movingTicks == 0) {
                generatedSpeed = 0;
                updateGeneratedRotation();
                sendData();
            }
            return;
        }
        if(rotation != 0 && maxSpeed > 0) {
            generatedSpeed = (int) Mth.clamp(rotation / 0.05f / 6, -maxSpeed, maxSpeed);
            if(generatedSpeed == 0)
                generatedSpeed = Math.signum(rotation);
            updateGeneratedRotation();
            sendData();
            coil.setResistance(resistance("on"));
            currentAngle = currentTarget;
            // degrees per tick = RPM * 360 / 60 / 20 = RPM * 0.3
            movingTicks = Math.max(1, Math.round(Math.abs(rotation / (generatedSpeed * 0.3f))));
        } else if(generatedSpeed == 0 && coil != null) {
            coil.setResistance(resistance("idle"));
        }
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(3);
        coil = builder.connect(resistance("idle"), builder.terminalNode(0), builder.terminalNode(1));
        control = builder.connect(1000f, builder.terminalNode(2), builder.terminalNode(1));
    }

    @Override
    protected void read(NBTTagCompound compound, boolean clientPacket) {
        super.read(compound, clientPacket);
        generatedSpeed = compound.getFloat("GeneratedSpeed");
        currentAngle = compound.getInteger("Angle");
        if(coil != null)
            coil.setResistance(resistance(generatedSpeed != 0 ? "on" : "idle"));
    }

    @Override
    protected void write(NBTTagCompound compound, boolean clientPacket) {
        super.write(compound, clientPacket);
        compound.setFloat("GeneratedSpeed", generatedSpeed);
        compound.setInteger("Angle", currentAngle);
    }

    @Override
    public float getGeneratedSpeed() {
        var s = getBlockState();
        return convertToDirection(generatedSpeed, s == null ? net.minecraft.util.EnumFacing.NORTH : s.getValue(ElectricMotorBlock.FACING));
    }

    @Override
    public float calculateImpact() {
        return lastStressApplied = 0;
    }

    @Override
    public void applyNewSpeed(float prevSpeed, float speed) {
        super.applyNewSpeed(prevSpeed, speed);
        if(Math.signum(prevSpeed) == Math.signum(speed))
            undoFlicker(this);
    }
}
