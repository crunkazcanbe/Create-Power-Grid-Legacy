/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.solarpanel;

import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.electricity.base.DirectionalElectricBlock;
import org.patryk3211.powergrid.electricity.wire.powercord.IAcceptCord;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.NumberFormats;
import org.patryk3211.powergrid.utility.VoxelShape;
import org.patryk3211.powergrid.utility.VoxelShaper;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Solar panel: a current source following the sun (time of day, weather, panel tilt, shade). Like upstream it has no wire
 * terminals: connect it with a power cord or a device connector. Each block is its own panel in the 1.12 port (upstream
 * can merge neighbours into a series string with the wrench; series them with cords instead).
 */
public class SolarPanelBlock extends DirectionalElectricBlock implements IAcceptCord, org.patryk3211.powergrid.electricity.deviceconnector.IAcceptConnector {
    private static final VoxelShaper SHAPER = VoxelShaper.forDirectional(VoxelShape.box(0, 6, 0, 16, 10, 16), EnumFacing.UP);

    public SolarPanelBlock() {
        super(Material.GLASS);
        setSoundType(SoundType.GLASS);
        setHardness(1.5f);
        setShape(state -> SHAPER.get(state.getValue(FACING)));
        tile(SolarPanelBlockEntity::new);
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        return getDefaultState().withProperty(FACING, ctx.getNearestLookingDirection());
    }

    @Override
    public boolean isPolarized() {
        return true;
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(TextFormatting.GRAY + "Voc " + TextFormatting.GOLD + NumberFormats.formatPrecise(SolarHelper.vocRef()) + " V  "
                + TextFormatting.GRAY + "Isc " + TextFormatting.GOLD + NumberFormats.formatPrecise(SolarHelper.iscRef()) + " A");
        tooltip.add(TextFormatting.GRAY + "Vmp " + TextFormatting.GOLD + NumberFormats.formatPrecise(SolarHelper.vmp()) + " V  "
                + TextFormatting.GRAY + "Imp " + TextFormatting.GOLD + NumberFormats.formatPrecise(SolarHelper.imp()) + " A");
        tooltip.add(TextFormatting.DARK_GRAY + Lang.translate("tooltip.solar_panel.connect").string());
    }
}
