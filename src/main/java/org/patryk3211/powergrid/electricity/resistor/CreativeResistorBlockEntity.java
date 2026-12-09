/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.resistor;

import net.minecraft.util.text.TextFormatting;
import org.patryk3211.powergrid.base.IHaveGoggleInformation;
import org.patryk3211.powergrid.electricity.base.SurfaceElectricBlock;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.NumberFormats;
import org.patryk3211.powergrid.utility.Unit;

import javax.annotation.Nullable;
import java.util.List;

public class CreativeResistorBlockEntity extends ResistorBlockEntity implements IHaveGoggleInformation {
    @Override
    protected ResistorValueBehaviour makeScroll() {
        var v = new ResistorValueBehaviour(Lang.translateDirect("devices.resistor.resistance"), this, 3, 72);
        v.onFace((be, dir) -> {
            var s = getBlockState();
            return s == null || dir == s.getValue(SurfaceElectricBlock.FACING).getOpposite();
        });
        return v;
    }

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        return null;
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        Lang.translate("gui.creative_resistor.info_header").forGoggles(tooltip);
        Lang.builder().translate("gui.creative_resistor.resistance").style(TextFormatting.GRAY).forGoggles(tooltip);
        var resistance = wire.getResistance();
        Lang.builder().text(NumberFormats.formatPrecise(resistance)).text(" ").add(Unit.RESISTANCE.get())
                .style(TextFormatting.BLUE).forGoggles(tooltip, 1);

        Lang.builder().translate("gui.creative_resistor.current").style(TextFormatting.GRAY).forGoggles(tooltip);
        float current = (float) wire.current();
        Lang.builder().text(NumberFormats.formatPrecise(current)).text(" ").add(Unit.CURRENT.get())
                .style(TextFormatting.GREEN).forGoggles(tooltip, 1);

        Lang.builder().translate("gui.creative_resistor.power").style(TextFormatting.GRAY).forGoggles(tooltip);
        Lang.builder().text(NumberFormats.formatPrecise(current * current * resistance)).text(" ").add(Unit.POWER.get())
                .style(TextFormatting.YELLOW).forGoggles(tooltip, 1);
        return true;
    }
}
