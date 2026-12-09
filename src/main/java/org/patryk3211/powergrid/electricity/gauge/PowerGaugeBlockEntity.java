/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.gauge;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.TextFormatting;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.info.customdisplay.CustomDisplayBehaviour;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.Unit;

import javax.annotation.Nullable;
import java.util.List;

public class PowerGaugeBlockEntity extends GaugeBlockEntity {
    private static final float[] MAX_VALUES = new float[] { 20, 200, 2000, 20000 };
    private ElectricWire series;
    private ElectricWire shunt;

    public PowerGaugeBlockEntity() {
        maxValue = MAX_VALUES[0];
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        gaugeValue = new GaugeValueBehaviour(Lang.translateDirect("devices.gauge.power"), Unit.POWER, MAX_VALUES, this);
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
    public void electricalTick() {
        applyPower(series);
    }

    @Override
    public void tick() {
        if(series != null) {
            var power = Math.abs(getValue());
            dialTarget = power > maxValue ? 1.125f : power / maxValue;
        }
        super.tick();
    }

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.fromConfig(this);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        float seriesResistance = resistance("series");
        builder.setTerminalCount(3);
        series = builder.connect(seriesResistance, builder.terminalNode(0), builder.terminalNode(1));
        shunt = builder.connect(resistance("shunt_range_20w"), builder.terminalNode(0), builder.terminalNode(2));
    }

    @Override
    public float getMaxValue() {
        return maxValue;
    }

    private void setMaxValue(float value) {
        maxValue = value;
        if(shunt != null) {
            String range;
            if(maxValue == 20) range = "shunt_range_20w";
            else if(maxValue == 200) range = "shunt_range_200w";
            else if(maxValue == 2000) range = "shunt_range_2kw";
            else if(maxValue == 20000) range = "shunt_range_20kw";
            else throw new IllegalArgumentException("Maximum value must match valid range");
            shunt.setResistance(resistance(range));
        }
    }

    @Override
    public TextFormatting getColor(float value) {
        return measurementColor(value, maxValue);
    }

    @Override
    public float getValue() {
        return (float) (series.current() * shunt.potentialDifference());
    }

    @Override
    public Unit getUnit() {
        return Unit.POWER;
    }

    public static TextFormatting measurementColor(float value, float maxValue) {
        if(value < maxValue * 0.01)
            return TextFormatting.DARK_GRAY;
        else if(value < maxValue * 0.5)
            return TextFormatting.DARK_AQUA;
        else if(value < maxValue * 0.75)
            return TextFormatting.GOLD;
        else
            return TextFormatting.RED;
    }

    @Override
    public float get(String name) {
        var lname = name.toLowerCase();
        if(lname.equals("i")) {
            return (float) series.current();
        } else if(lname.equals("v")) {
            return (float) shunt.potentialDifference();
        }
        return getValue();
    }

    @Override
    protected CustomDisplayBehaviour displayBehaviour() {
        return new CustomDisplayBehaviour(this, getUnit(), false, null, this::getColor, "I * V");
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        Lang.builder().translate("gui.power_meter.title").style(TextFormatting.GRAY).forGoggles(tooltip);
        display.format(getValue(), this).forGoggles(tooltip, 1);
        return true;
    }
}
