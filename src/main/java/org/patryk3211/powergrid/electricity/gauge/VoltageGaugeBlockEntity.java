/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.gauge;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.TextFormatting;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.Unit;

import java.util.List;

public class VoltageGaugeBlockEntity extends GaugeBlockEntity {
    private static final float[] MAX_VALUES = new float[] { 2, 20, 200, 2000 };

    private IElectricNode node1;
    private IElectricNode node2;
    private ElectricWire connection;

    public VoltageGaugeBlockEntity() {
        maxValue = MAX_VALUES[0];
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        gaugeValue = new GaugeValueBehaviour(Lang.translateDirect("devices.gauge.voltage"), Unit.VOLTAGE, MAX_VALUES, this);
        gaugeValue.withCallback(i -> {
            setMaxValue(MAX_VALUES[i]);
            sendData();
        });
        behaviours.add(gaugeValue);
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        setMaxValue(MAX_VALUES[gaugeValue.getValue()]);
    }

    @Override
    public void tick() {
        if(node1 != null) {
            var potential = Math.abs(getValue());
            dialTarget = potential > maxValue ? 1.125f : potential / maxValue;
        }
        super.tick();
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        node1 = builder.terminalNode(0);
        node2 = builder.terminalNode(1);
        connection = builder.connect(resistance("range_2v"), node1, node2);
    }

    @Override
    public float getMaxValue() {
        return maxValue;
    }

    private void setMaxValue(float value) {
        maxValue = value;
        if(connection != null) {
            String range;
            if(maxValue == 2) range = "range_2v";
            else if(maxValue == 20) range = "range_20v";
            else if(maxValue == 200) range = "range_200v";
            else if(maxValue == 2000) range = "range_2kv";
            else throw new IllegalArgumentException("Maximum value must match valid range");
            connection.setResistance(resistance(range));
        }
    }

    @Override
    public TextFormatting getColor(float value) {
        return measurementColor(value, maxValue);
    }

    @Override
    public float getValue() {
        return (float) (node1.getVoltage() - node2.getVoltage());
    }

    @Override
    public Unit getUnit() {
        return Unit.VOLTAGE;
    }

    public static TextFormatting measurementColor(float value, float maxValue) {
        if(value < maxValue * 0.01)
            return TextFormatting.DARK_GRAY;
        else if(value < maxValue * 0.5)
            return TextFormatting.GREEN;
        else if(value < maxValue * 0.75)
            return TextFormatting.BLUE;
        else
            return TextFormatting.LIGHT_PURPLE;
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        Lang.builder().translate("gui.voltage_meter.title").style(TextFormatting.GRAY).forGoggles(tooltip);
        display.format(getValue(), this).forGoggles(tooltip, 1);
        return true;
    }
}
