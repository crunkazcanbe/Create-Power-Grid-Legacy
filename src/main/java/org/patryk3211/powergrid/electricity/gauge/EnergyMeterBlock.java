/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.gauge;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import nl.melonstudios.create.item.ItemWrench;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.info.ElectricTooltips;
import org.patryk3211.powergrid.electricity.info.IHaveElectricProperties;
import org.patryk3211.powergrid.utility.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;

public class EnergyMeterBlock extends HorizontalElectricBlock implements IHaveElectricProperties {
    /** PGGui id of the energy meter screen */
    public static final int GUI_ID = 111;   // 100-103 = circuit design table + board

    private static final TerminalBoundingBox[] TERMINALS_NORTH = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.INPUT, 2, 16, 0, 5, 18, 2),
            new TerminalBoundingBox(IDecoratedTerminal.OUTPUT, 11, 16, 0, 14, 18, 2),
            new TerminalBoundingBox(IDecoratedTerminal.COMMON, 6.5, 16, 0, 9.5, 18, 2)
                    .withColor(IDecoratedTerminal.BLUE)
    };

    private static final VoxelShape SHAPE = VoxelShape.box(1, 0, 0, 15, 16, 6);

    public EnergyMeterBlock() {
        super(Material.IRON);
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS_NORTH, SHAPE));
        tile(EnergyMeterBlockEntity::new);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        if(player.getHeldItem(hand).getItem() instanceof ItemWrench)
            return false;
        if(world.isRemote)
            player.openGui(PowerGrid.instance, GUI_ID, world, pos.getX(), pos.getY(), pos.getZ());
        return true;
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state) {
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        return world.getTileEntity(pos) instanceof EnergyMeterBlockEntity be ? be.pulses() : 0;
    }

    @Override
    public void appendProperties(ItemStack stack, @Nullable EntityPlayer player, List<String> tooltip) {
        ElectricTooltips.currentMax(this, "series", tooltip);
    }
}
