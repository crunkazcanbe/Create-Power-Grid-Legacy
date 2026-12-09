/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.fan;

import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;

/** A fan run by current: speed = 64 x current (capped at 256), like Create's encased fan otherwise. */
public class ElectricFanBlockEntity extends ElectricBlockEntity {
    public final AirStream airCurrent = new AirStream();
    private ElectricWire motor;
    private int prevSpeed;
    private int scanCooldown;
    private boolean updateAirFlow = true;

    public float getSpeed() {
        if(motor == null)
            return 0;
        double speed = motor.current() * 64;
        if(Math.abs(speed) < 1)
            return 0;
        if(speed > 256) speed = 256;
        else if(speed < -256) speed = -256;
        return (float) speed;
    }

    public void blockInFrontChanged() {
        updateAirFlow = true;
    }

    @Override
    public void tick() {
        super.tick();
        var state = getBlockState();
        if(state == null || !(state.getBlock() instanceof ElectricFanBlock))
            return;
        var facing = state.getValue(ElectricFanBlock.FACING);
        int speed = (int) getSpeed();
        if(speed != prevSpeed) {
            prevSpeed = speed;
            updateAirFlow = true;
        }
        if(scanCooldown-- <= 0) {
            scanCooldown = 30;
            updateAirFlow = true;
        }
        if(updateAirFlow) {
            updateAirFlow = false;
            airCurrent.scan(world, pos, facing, speed);
        }
        if(speed == 0)
            return;
        airCurrent.tick(world, pos, facing, speed, isVirtual());
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        motor = builder.connect(resistance(), builder.terminalNode(0), builder.terminalNode(1));
    }
}
