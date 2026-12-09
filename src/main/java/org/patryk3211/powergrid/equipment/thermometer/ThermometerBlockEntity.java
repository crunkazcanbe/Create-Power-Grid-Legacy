/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.equipment.thermometer;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.TextFormatting;
import nl.melonstudios.create.tileentity.IDisplaySource;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.IHaveGoggleInformation;
import org.patryk3211.powergrid.base.SmartBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.Mth;
import org.patryk3211.powergrid.utility.NumberFormats;
import org.patryk3211.powergrid.utility.Unit;

import java.util.List;

public class ThermometerBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, IDisplaySource {
    public float maxState;
    public float maxTemperature;

    public float dialTarget;
    public float prevDialState;
    public float dialState;

    public int redstoneOutput;

    public float temperature() {
        var state = getBlockState();
        if(state == null || !(state.getBlock() instanceof ThermometerBlock))
            return ThermalBehaviour.getAmbientTemperature(world, pos);
        var facing = state.getValue(ThermometerBlock.FACING);
        var thermal = BlockEntityBehaviour.get(world, pos.offset(facing), ThermalBehaviour.TYPE);
        if(thermal != null) {
            return thermal.getTemperature();
        }
        return ThermalBehaviour.getAmbientTemperature(world, pos);
    }

    @Override
    public void tick() {
        super.tick();
        var temperature = temperature();
        if(temperature > maxTemperature)
            maxTemperature = temperature;
        dialTarget = Mth.clamp((temperature - 22f) / (175 - 22), 0, 1.125f);
        if(!Float.isNaN(dialTarget)) {
            prevDialState = dialState;
            dialState += (dialTarget - dialState) * .125f;
            if (dialState > 1 && world.rand.nextFloat() < 1 / 2f)
                dialState -= (dialState - 1) * world.rand.nextFloat();
            if(maxState < dialState) {
                maxState = dialState;
                markDirty();
            }
            var newOutput = Mth.floor(Mth.clamp(dialTarget * 15, 0, 15));
            if(newOutput != redstoneOutput) {
                redstoneOutput = newOutput;
                if(!world.isRemote)
                    world.updateComparatorOutputLevel(pos, getBlockType());
            }
        }
    }

    public void resetMax() {
        maxState = dialState;
        maxTemperature = temperature();
        markDirty();
        sendData();
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.setFloat("Max", maxTemperature);
        tag.setFloat("MaxState", maxState);
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        maxTemperature = tag.getFloat("Max");
        maxState = tag.getFloat("MaxState");
    }

    static TextFormatting color(float temperature) {
        if(temperature > 150) return TextFormatting.RED;
        if(temperature > 125) return TextFormatting.YELLOW;
        return TextFormatting.GREEN;
    }

    static String tempText(float t) {
        return t > 175 ? ">175.0" : NumberFormats.formatConstant(t);
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        Lang.translate("gui.gauge.info_header").forGoggles(tooltip);
        Lang.translate("gui.thermometer.title").style(TextFormatting.GRAY).forGoggles(tooltip);
        var temperature = temperature();
        Lang.text(tempText(temperature)).text(" ").add(Unit.TEMPERATURE.get()).style(color(temperature)).forGoggles(tooltip);
        Lang.translate("gui.thermometer.max_title").style(TextFormatting.GRAY).forGoggles(tooltip);
        Lang.text(tempText(maxTemperature)).text(" ").add(Unit.TEMPERATURE.get()).style(color(maxTemperature)).forGoggles(tooltip);
        Lang.translate("gui.thermometer.click").style(TextFormatting.DARK_GRAY).forGoggles(tooltip);
        return true;
    }

    /** Display Link source: current temperature (upstream ThermometerDisplaySource "current" mode) */
    @Override
    public String displayText() {
        return getBlockType().getLocalizedName() + "|" + tempText(temperature()) + " " + TextFormatting.getTextWithoutFormattingCodes(Unit.TEMPERATURE.string());
    }
}
