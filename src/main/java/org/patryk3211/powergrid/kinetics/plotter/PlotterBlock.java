/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.plotter;

import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import nl.melonstudios.create.util.interfaces.IRotate;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.info.ElectricTooltips;
import org.patryk3211.powergrid.electricity.info.IHaveElectricProperties;
import org.patryk3211.powergrid.electricity.info.customdisplay.CustomDisplayBehaviour;
import org.patryk3211.powergrid.utility.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;

/** Chart recorder: paper driven by a shaft (>= 16 RPM) records the voltage across its terminals. */
public class PlotterBlock extends HorizontalElectricBlock implements IRotate, IHaveElectricProperties {
    public static final TerminalBoundingBox[] TERMINALS = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 9, 12, 1, 11, 14, 3).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.NEGATIVE, 5, 12, 1, 7, 14, 3).withColor(IDecoratedTerminal.BLUE)
    };

    public static final VoxelShape SHAPE = VoxelShape.box(0, 0, 0, 16, 12, 16);

    public PlotterBlock() {
        super(Material.WOOD);
        setSoundType(SoundType.WOOD);
        setHarvestLevel("axe", 0);
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS, SHAPE));
        tile(PlotterBlockEntity::new);
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        var player = !ctx.isSneaking() ? ctx.getHorizontalDirection().getOpposite() : ctx.getHorizontalDirection();
        return getDefaultState().withProperty(HORIZONTAL_FACING, player);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
        if(CustomDisplayBehaviour.use(world, pos, player, hand))
            return true;
        if(hand == EnumHand.MAIN_HAND) {
            ItemStack item = player.getHeldItem(hand);
            if(item.getItem() == Items.DYE) {
                if(!world.isRemote && world.getTileEntity(pos) instanceof PlotterBlockEntity be)
                    be.setColor(EnumDyeColor.byDyeDamage(item.getMetadata()));
                return true;
            }
        }
        return false;
    }

    @Override
    public EnumFacing.Axis getRotationAxis(IBlockState state) {
        return state.getValue(HORIZONTAL_FACING).rotateY().getAxis();
    }

    @Override
    public boolean hasShaftTowards(World world, BlockPos pos, IBlockState state, EnumFacing face) {
        return face.getAxis() == getRotationAxis(state);
    }

    @Override
    public void appendProperties(ItemStack stack, @Nullable EntityPlayer player, List<String> tooltip) {
        ElectricTooltips.voltageMax(2000, tooltip);
    }
}
