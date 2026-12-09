package org.patryk3211.powergrid.electricity.electricswitch;

import net.minecraft.nbt.NBTTagCompound;

/** Create's LerpedFloat with the LINEAR chaser (the part Power Grid uses): value moves towards a target by speed per tick. */
public final class LinearChaser {
    private float value, previous, target, speed;

    public LinearChaser startWithValue(float v) { value = previous = target = v; return this; }

    public LinearChaser chase(float target, float speed) { this.target = target; this.speed = speed; return this; }

    public void updateChaseTarget(float target) { this.target = target; }

    public void tickChaser() {
        previous = value;
        if (value < target) value = Math.min(target, value + speed);
        else if (value > target) value = Math.max(target, value - speed);
    }

    public float getValue() { return value; }

    public float getValue(float partialTicks) { return previous + (value - previous) * partialTicks; }

    public void setValue(float v) { previous = value; value = v; }

    public void setValueNoUpdate(float v) { value = previous = v; }

    public boolean settled() { return value == target || speed == 0 && previous == value; }

    public NBTTagCompound writeNBT() {
        NBTTagCompound t = new NBTTagCompound();
        t.setFloat("Value", value);
        t.setFloat("Target", target);
        t.setFloat("Speed", speed);
        return t;
    }

    /** {@code clientPacket}: keep animating from the current value (no snap) unless the jump is large */
    public void readNBT(NBTTagCompound t, boolean clientPacket) {
        float v = t.getFloat("Value");
        if (!clientPacket || Math.abs(v - value) > 0.25f) { value = previous = v; }
        target = t.getFloat("Target");
        speed = t.getFloat("Speed");
    }
}
