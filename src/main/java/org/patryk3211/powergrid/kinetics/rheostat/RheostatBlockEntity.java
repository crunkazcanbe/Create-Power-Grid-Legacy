/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.rheostat;

import net.minecraft.util.EnumFacing;
import net.minecraft.util.text.TextFormatting;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.IHaveGoggleInformation;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.resistor.ResistorValueBehaviour;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.kinetics.base.TunedBlock;
import org.patryk3211.powergrid.kinetics.base.TunedBlockEntity;
import org.patryk3211.powergrid.utility.Lang;

import javax.annotation.Nullable;
import java.util.List;

/** Potentiometer turned by a shaft: total resistance from the value box, the tap moves with rotation. */
public class RheostatBlockEntity extends TunedBlockEntity implements IHaveGoggleInformation {
    protected ResistorValueBehaviour value;

    protected ElectricWire half1;
    protected ElectricWire half2;

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        value = new ResistorValueBehaviour(Lang.translateDirect("devices.resistor.resistance"), this, -2, 18);
        value.withCallback($ -> refreshParameters());
        value.onFace((be, dir) -> {
            var s = getBlockState();
            return s == null || dir != s.getValue(TunedBlock.HORIZONTAL_FACING) && dir.getAxis() != EnumFacing.Axis.Y;
        });
        behaviours.add(value);
        super.addBehaviours(behaviours);
    }

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.fromConfig(this);
    }

    public float getRatio() {
        if(arm == null)
            return 0.01f;
        return arm.getValue() * 0.98f + 0.01f;
    }

    @Override
    public float resistance() {
        return value == null ? 1 : value.getResistance();
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(3);
        float ratio = getRatio();
        half1 = builder.connect((1 - ratio) * resistance(), builder.terminalNode(0), builder.terminalNode(1));
        half2 = builder.connect(ratio * resistance(), builder.terminalNode(1), builder.terminalNode(2));
    }

    @Override
    public void refreshParameters() {
        if(half1 == null)
            return;
        float ratio = getRatio();
        half1.setResistance((1 - ratio) * resistance());
        half2.setResistance(ratio * resistance());
    }

    @Override
    public void electricalTick() {
        applyPower(half1);
        applyPower(half2);
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        if(!isPlayerSneaking)
            return false;
        Lang.builder().translate("gui.rheostat.info_header").forGoggles(tooltip);
        Lang.builder().translate("gui.rheostat.ratio").style(TextFormatting.GRAY).forGoggles(tooltip);
        var ratio = getRatio();
        Lang.number(1 - ratio).text(" : ").add(Lang.number(ratio)).style(TextFormatting.AQUA).forGoggles(tooltip, 1);
        return true;
    }
}
