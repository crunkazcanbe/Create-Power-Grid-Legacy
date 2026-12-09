/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.febridge;

import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.Rotation4ElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.NumberFormats;
import org.patryk3211.powergrid.utility.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;

/**
 * FE Inverter: takes Forge Energy (from any FE mod, on its back face) and outputs a DC voltage on its +/- terminals;
 * the green control terminal throttles the output (upstream values: 2 FE per volt, 10 FE per watt).
 */
public class FEInverterBlock extends Rotation4ElectricBlock {
    private static final VoxelShape SHAPE_DOWN = VoxelShape.box(0, 0, 0, 16, 3, 16).or(VoxelShape.box(1, 3, 1, 15, 6, 15));

    private static final TerminalBoundingBox[] TERMINALS_DOWN = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 10, 4, 0, 12, 7, 3)
                    .withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.NEGATIVE, 7, 4, 0, 9, 7, 3)
                    .withColor(IDecoratedTerminal.BLUE),
            new TerminalBoundingBox(IDecoratedTerminal.CONTROL, 4, 4, 0, 6, 7, 3)
                    .withColor(IDecoratedTerminal.GREEN)
    };

    public FEInverterBlock() {
        super(Material.IRON);
        setSoundType(SoundType.METAL);
        setTerminalCollection(rotation4DownTerminals(this, TERMINALS_DOWN, SHAPE_DOWN));
        tile(FEInverterBlockEntity::new);
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        var e = ModdedConfigs.server().electricity;
        tooltip.add(TextFormatting.GRAY + Lang.translate("tooltip.power.max").string() + " " + TextFormatting.GOLD
                + NumberFormats.formatPrecise(FEInverterBlockEntity.energyBufferSize() / e.forgeEnergyPerWatt.getF() / e.forgeEnergyPerVolt.getF()) + " W");
        tooltip.add(TextFormatting.GRAY + Lang.translate("tooltip.device_connector.rate").string());
        tooltip.add(TextFormatting.DARK_AQUA + " " + NumberFormats.formatPrecise(e.forgeEnergyPerWatt.getF()) + " " + Lang.translate("tooltip.device_connector.fe_w").string());
        tooltip.add(TextFormatting.GRAY + Lang.translate("tooltip.fe_inverter.voltage").string());
        tooltip.add(TextFormatting.DARK_AQUA + " " + NumberFormats.formatPrecise(e.forgeEnergyPerVolt.getF()) + " " + Lang.translate("tooltip.fe_inverter.fe_v").string());
    }
}
