/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.general.ceilingtile.lamp;

import net.minecraft.util.EnumFacing;
import org.patryk3211.powergrid.electricity.light.fixture.AbstractLightFixtureBlockEntity;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;

public class CeilingTileLampBlockEntity extends AbstractLightFixtureBlockEntity {
    private SwitchedWire filament;

    public CeilingTileLampBlockEntity() {
        super(false);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        filament = builder.connectSwitch(1, builder.terminalNode(0), builder.terminalNode(1), false);
    }

    @Override
    public void electricalTick() {
        super.electricalTick();
        if(bulbState != null)
            bulbState.runSpecialEffects(world, pos, EnumFacing.DOWN);
    }

    @Override
    public SwitchedWire getFilament() {
        return filament;
    }

    @Override
    public void setPowerLevel(int bulbPower) {
        var state = switch(bulbPower) {
            case 0 -> bulbState == null ? CeilingTileLampBlock.State.EMPTY : CeilingTileLampBlock.State.LAMP;
            case 1 -> CeilingTileLampBlock.State.LAMP_LOW_POWER;
            case 2 -> CeilingTileLampBlock.State.LAMP_ON;
            default -> CeilingTileLampBlock.State.LAMP;
        };
        var s = world.getBlockState(pos);
        if(s.getBlock() instanceof CeilingTileLampBlock && s.getValue(CeilingTileLampBlock.STATE) != state)
            world.setBlockState(pos, s.withProperty(CeilingTileLampBlock.STATE, state), 3);
    }

    @Override
    public int getPowerLevel() {
        var s = world.getBlockState(pos);
        if(!(s.getBlock() instanceof CeilingTileLampBlock))
            return 0;
        return switch(s.getValue(CeilingTileLampBlock.STATE)) {
            case LAMP_LOW_POWER -> 1;
            case LAMP_ON -> 2;
            default -> 0;
        };
    }
}
