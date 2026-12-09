/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.gauge;

import net.minecraft.util.text.TextFormatting;
import nl.melonstudios.create.tileentity.IDisplaySource;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.IHaveGoggleInformation;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.info.customdisplay.CustomDisplayBehaviour;
import org.patryk3211.powergrid.electricity.info.customdisplay.IVarSet;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.Mth;
import org.patryk3211.powergrid.utility.Unit;

import java.util.List;

public abstract class GaugeBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation, IVarSet, IDisplaySource {
    protected GaugeValueBehaviour gaugeValue;
    protected CustomDisplayBehaviour display;
    protected float maxValue;

    public float dialTarget;
    public float prevDialState;
    public float dialState;
    public int redstoneOutput;

    @Override
    public void tick() {
        super.tick();
        if(!Float.isNaN(dialTarget)) {
            prevDialState = dialState;
            dialState += (dialTarget - dialState) * .125f;
            if (dialState > 1 && world.rand.nextFloat() < 1 / 2f)
                dialState -= (dialState - 1) * world.rand.nextFloat();
            var newOutput = Mth.floor(Mth.clamp(dialTarget * 15, 0, 15));
            if(newOutput != redstoneOutput) {
                redstoneOutput = newOutput;
                if(!world.isRemote)
                    world.updateComparatorOutputLevel(pos, getBlockType());
            }
        }
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        display = displayBehaviour();
        behaviours.add(display);
    }

    protected CustomDisplayBehaviour displayBehaviour() {
        return new CustomDisplayBehaviour(this, getUnit(), this instanceof CurrentGaugeBlockEntity, this::getMaxValue, this::getColor, "x");
    }

    public float getProgress() {
        return Mth.clamp(dialTarget, 0, 1);
    }

    public String getCustomFormatted() {
        return display.format(getValue(), this).string();
    }

    public abstract float getMaxValue();
    public abstract TextFormatting getColor(float value);
    public abstract float getValue();
    public abstract Unit getUnit();

    @Override
    public float get(String name) {
        float x = getValue();
        float max = getMaxValue();
        if(x > max)
            return max;
        if(x < -max)
            return -max;
        return x;
    }

    /** Display Link source (Create Legacy+): title | custom formatted reading */
    @Override
    public String displayText() {
        behaviours();
        return getBlockType().getLocalizedName() + "|" + net.minecraft.util.text.TextFormatting.getTextWithoutFormattingCodes(getCustomFormatted()).trim();
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        Lang.translate("gui.gauge.info_header").forGoggles(tooltip);
        return true;
    }
}
