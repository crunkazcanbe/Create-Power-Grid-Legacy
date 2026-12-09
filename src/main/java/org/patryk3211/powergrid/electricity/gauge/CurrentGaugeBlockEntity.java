/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.gauge;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.TextFormatting;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.Unit;

import javax.annotation.Nullable;
import java.util.List;

public class CurrentGaugeBlockEntity extends GaugeBlockEntity {
    private static final float[] MAX_VALUES = new float[] { 0.02f, 0.2f, 2.0f, 20.0f };
    private ElectricWire wire;

    public CurrentGaugeBlockEntity() {
        maxValue = MAX_VALUES[0];
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        gaugeValue = new GaugeValueBehaviour(Lang.translateDirect("devices.gauge.current"), Unit.CURRENT, MAX_VALUES, this);
        gaugeValue.withCallback(i -> {
            maxValue = MAX_VALUES[i];
            sendData();
        });
        behaviours.add(gaugeValue);
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        maxValue = MAX_VALUES[gaugeValue.getValue()];
    }

    @Override
    public void tick() {
        if(wire != null) {
            var current = Math.abs(getValue());
            dialTarget = current > maxValue ? 1.125f : current / maxValue;
        }
        super.tick();
    }

    @Override
    public void electricalTick() {
        applyPower(wire);
    }

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.fromConfig(this);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        float resistance = resistance();
        builder.setTerminalCount(2);
        wire = builder.connect(resistance, builder.terminalNode(0), builder.terminalNode(1));
    }

    @Override
    public float getMaxValue() {
        return maxValue;
    }

    @Override
    public TextFormatting getColor(float value) {
        return measurementColor(value, maxValue);
    }

    @Override
    public float getValue() {
        return (float) wire.current();
    }

    @Override
    public Unit getUnit() {
        return Unit.CURRENT;
    }

    public static TextFormatting measurementColor(float value, float maxValue) {
        if(value < maxValue * 0.01)
            return TextFormatting.DARK_GRAY;
        else if(value < maxValue * 0.5)
            return TextFormatting.GREEN;
        else if(value < maxValue * 0.75)
            return TextFormatting.YELLOW;
        else
            return TextFormatting.RED;
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        Lang.builder().translate("gui.current_meter.title").style(TextFormatting.GRAY).forGoggles(tooltip);
        display.format(getValue(), this).forGoggles(tooltip, 1);
        return true;
    }
}
