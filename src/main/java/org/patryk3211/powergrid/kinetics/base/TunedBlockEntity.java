/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2
 * (sequenced gearshift "turn angle" stepping not ported: Create Legacy+ has no sequence context on the receiver).
 */
package org.patryk3211.powergrid.kinetics.base;

import net.minecraft.nbt.NBTTagCompound;
import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.electricity.base.ElectricKineticBlockEntity;
import org.patryk3211.powergrid.electricity.electricswitch.LinearChaser;
import org.patryk3211.powergrid.utility.Mth;

public abstract class TunedBlockEntity extends ElectricKineticBlockEntity {
    public LinearChaser arm = new LinearChaser().startWithValue(1);

    @Override
    public void initialize() {
        super.initialize();
        sendData();
    }

    @Override
    public float calculateImpact() {
        return this.lastStressApplied = BlockValues.impact(getBlockType());
    }

    private float getChaseSpeed() {
        return Mth.clamp(Math.abs(getSpeed()) / 60.0f * 0.05f, 0, 1);
    }

    @Override
    public void onSpeedChanged(float previousSpeed) {
        super.onSpeedChanged(previousSpeed);
        float speed = getSpeed();
        if(speed == 0) {
            arm.chase(arm.getValue(), 0);
            sendData();
            return;
        }
        arm.chase(speed > 0 ? 1 : 0, getChaseSpeed());
        sendData();
    }

    public abstract void refreshParameters();

    @Override
    public void tick() {
        super.tick();
        arm.tickChaser();

        if(!arm.settled()) {
            if(getSpeed() == 0) {
                arm.updateChaseTarget(arm.getValue());
            }
            refreshParameters();
            markDirty();
        }
    }

    @Override
    protected void write(NBTTagCompound compound, boolean clientPacket) {
        super.write(compound, clientPacket);
        compound.setTag("Arm", arm.writeNBT());
    }

    @Override
    protected void read(NBTTagCompound compound, boolean clientPacket) {
        super.read(compound, clientPacket);
        if(compound.hasKey("Arm"))
            arm.readNBT(compound.getCompoundTag("Arm"), clientPacket);
        refreshParameters();
    }
}
