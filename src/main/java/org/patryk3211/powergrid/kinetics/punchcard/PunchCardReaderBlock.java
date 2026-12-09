/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.punchcard;

import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import org.patryk3211.powergrid.base.CustomProperties;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.kinetics.base.ElectricKineticBlock;
import org.patryk3211.powergrid.utility.VoxelShape;

import java.util.List;

/** Punch card reader: a shaft along its side advances the card one row per turn; holes in the row close the 8 switches. */
public class PunchCardReaderBlock extends ElectricKineticBlock {
    public static final PropertyDirection HORIZONTAL_FACING = CustomProperties.HORIZONTAL_FACING;

    private static TerminalBoundingBox bit(int i, double x1, double y1, double z1, double x2, double y2, double z2) {
        return new TerminalBoundingBox(new TextComponentString("Bit " + i), x1, y1, z1, x2, y2, z2);
    }

    private static final TerminalBoundingBox[] TERMINALS = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.COMMON, 7, 12, 11, 9, 14, 13),
            bit(1, 4, 11.5, 12, 6, 13.5, 13.5),
            bit(2, 4, 8.75, 13, 6, 10.75, 14.5),
            bit(3, 4, 6, 14, 6, 8, 15.5),
            bit(4, 4, 3, 15, 6, 5, 16.5),
            bit(5, 10, 3, 15, 12, 5, 16.5),
            bit(6, 10, 6, 14, 12, 8, 15.5),
            bit(7, 10, 8.75, 13, 12, 10.75, 14.5),
            bit(8, 10, 11.5, 12, 12, 13.5, 13.5),
    };

    private static final VoxelShape SHAPE = VoxelShape.union(VoxelShape.box(0, 0, 0, 16, 17, 12), VoxelShape.box(0, 0, 12, 16, 5, 16));

    public PunchCardReaderBlock() {
        super(Material.IRON);
        setTerminalCollection(HorizontalElectricBlock.horizontalNorthTerminals(this, TERMINALS, SHAPE));
        tile(PunchCardReaderBlockEntity::new);
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        builder.add(HORIZONTAL_FACING);
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        var f = !ctx.isSneaking() ? ctx.getHorizontalDirection().getOpposite() : ctx.getHorizontalDirection();
        return getDefaultState().withProperty(HORIZONTAL_FACING, f);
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
    public boolean hasComparatorInputOverride(IBlockState state) { return true; }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        var te = world.getTileEntity(pos);
        return te instanceof PunchCardReaderBlockEntity r ? r.getRedstoneOutput() : 0;
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        var te = world.getTileEntity(pos);
        if(te instanceof PunchCardReaderBlockEntity r) r.dropItems();
        super.breakBlock(world, pos, state);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
        if(side != EnumFacing.UP && side != state.getValue(HORIZONTAL_FACING))
            return false;
        var te = world.getTileEntity(pos);
        if(!(te instanceof PunchCardReaderBlockEntity be)) return false;
        var stack = player.getHeldItem(hand);
        if(world.isRemote) return stack.isEmpty() || stack.getItem() instanceof PunchCardItem;
        if(stack.isEmpty()) {
            player.setHeldItem(hand, be.extractCard());
            return true;
        } else if(stack.getItem() instanceof PunchCardItem) {
            if(be.insertCard(stack)) {
                stack.shrink(1);
                return true;
            }
        }
        return false;
    }

    @Override
    public IBlockState getRotatedBlockState(IBlockState state, EnumFacing face) {
        return state.withProperty(HORIZONTAL_FACING, state.getValue(HORIZONTAL_FACING).rotateY());
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rot) {
        return state.withProperty(HORIZONTAL_FACING, rot.rotate(state.getValue(HORIZONTAL_FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
        return state.withRotation(mirrorIn.toRotation(state.getValue(HORIZONTAL_FACING)));
    }
}
