package org.patryk3211.powergrid.circuits.compat;

import org.patryk3211.powergrid.utility.Mth;

/** the parts of catnip's LerpedFloat the circuit components use (linear / exponential chase) */
public final class LerpedFloat {
    public enum Chaser { LINEAR, EXP }
    private float value, previous, target, speed;
    private Chaser chaser = Chaser.LINEAR;

    public static LerpedFloat linear() { return new LerpedFloat(); }

    public LerpedFloat chase(double target, double speed, Chaser chaser) {
        this.target = (float) target; this.speed = (float) speed; this.chaser = chaser;
        return this;
    }

    public LerpedFloat startWithValue(double v) { value = previous = (float) v; return this; }
    public void setValue(double v) { previous = value; value = (float) v; }
    public void updateChaseTarget(float t) { target = t; }

    public void tickChaser() {
        previous = value;
        if (chaser == Chaser.LINEAR) {
            float d = target - value;
            value += Math.signum(d) * Math.min(Math.abs(d), speed);
        } else {
            value += (target - value) * speed;
            if (Math.abs(target - value) < 1e-4f) value = target;
        }
    }

    public float getValue() { return value; }
    public float getValue(float partial) { return Mth.lerp(partial, previous, value); }
    public float getChaseTarget() { return target; }
    public boolean settled() { return Math.abs(target - value) < 1e-3f; }
}
