/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.electricswitch;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import nl.melonstudios.create.util.interfaces.IRotate;
import org.patryk3211.powergrid.base.CustomProperties;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.utility.VoxelShape;
import org.patryk3211.powergrid.utility.VoxelShaper;

import javax.annotation.Nullable;
import java.util.List;

/** Two blocks long, a Create shaft swings its rod between the two contacts. Takes any wire. */
public class HvSwitchBlock extends KineticElectricBlock {
    public static final PropertyDirection HORIZONTAL_FACING = CustomProperties.HORIZONTAL_FACING;
    public static final PropertyInteger PART = PropertyInteger.create("part", 0, 1);

    private static final VoxelShape SHAPE_0 = VoxelShape.box(0, 0, 0, 4, 16, 16)
            .or(VoxelShape.box(4, 0, 0, 12, 12, 12), VoxelShape.box(12, 0, 0, 16, 16, 16));
    private static final VoxelShape SHAPE_1 = VoxelShape.box(4, 0, 9, 12, 5, 15)
            .or(VoxelShape.box(4, 5, 10, 12, 12, 14));

    private static final TerminalBoundingBox TERMINAL_0 = new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 6, 12, 0, 10, 16, 4);
    private static final TerminalBoundingBox TERMINAL_1 = new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 6, 0, 15, 10, 4, 16);

    public HvSwitchBlock() {
        super(Material.IRON);
        setHardness(2.0f);
        var shapers = new VoxelShaper[] {
                VoxelShaper.forHorizontal(SHAPE_0, EnumFacing.SOUTH),
                VoxelShaper.forHorizontal(SHAPE_1, EnumFacing.SOUTH)
        };
        setTerminalCollection(BlockStateTerminalCollection
                .builder(this)
                .forAllStates(state -> {
                    var part = state.getValue(PART);
                    var terminal = part == 0 ? TERMINAL_0 : TERMINAL_1;
                    var facing = state.getValue(HORIZONTAL_FACING);
                    terminal = terminal.rotateAroundY((int) facing.getHorizontalAngle());
                    return part == 0 ?
                            new TerminalBoundingBox[] { terminal, null } :
                            new TerminalBoundingBox[] { null, terminal };
                })
                .withShapeMapper(state -> shapers[state.getValue(PART)].get(state.getValue(HORIZONTAL_FACING)))
                .build());
        tile(HvSwitchBlockEntity::new);
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HORIZONTAL_FACING);
        builder.add(PART);
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return state.getValue(PART) == 0;
    }

    @Nullable
    @Override
    public TileEntity createNewTileEntity(World worldIn, int meta) {
        return getStateFromMeta(meta).getValue(PART) == 0 ? new HvSwitchBlockEntity() : null;
    }

    @Nullable
    static EnumFacing preferredHorizontalFacing(PlaceContext ctx) {
        EnumFacing preferred = null;
        for(EnumFacing side : EnumFacing.HORIZONTALS) {
            IBlockState s = ctx.world.getBlockState(ctx.pos.offset(side));
            if(s.getBlock() instanceof IRotate r && r.hasShaftTowards(ctx.world, ctx.pos.offset(side), s, side.getOpposite())) {
                if(preferred != null && preferred.getAxis() != side.getAxis()) return null;
                preferred = side;
            }
        }
        return preferred;
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        var preferred = preferredHorizontalFacing(ctx);
        if(ctx.isSneaking())
            preferred = null;
        var facing = ctx.getHorizontalDirection();
        return getDefaultState()
                .withProperty(PART, 0)
                .withProperty(HORIZONTAL_FACING, preferred != null ? preferred.rotateY() : facing);
    }

    @Override
    public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack) {
        super.onBlockPlacedBy(world, pos, state, placer, stack);
        if(world.isRemote || state.getValue(PART) != 0)
            return;
        var other = pos.offset(state.getValue(HORIZONTAL_FACING));
        if(!world.getBlockState(other).getBlock().isReplaceable(world, other)) {
            world.destroyBlock(pos, true);
            return;
        }
        world.setBlockState(other, state.withProperty(PART, 1), 3);
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        super.breakBlock(world, pos, state);
        var facing = state.getValue(HORIZONTAL_FACING);
        var other = state.getValue(PART) == 0 ? pos.offset(facing) : pos.offset(facing.getOpposite());
        if(world.getBlockState(other).getBlock() == this)
            world.setBlockToAir(other);
    }

    @Override
    public void getDrops(net.minecraft.util.NonNullList<ItemStack> drops, net.minecraft.world.IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        if(state.getValue(PART) == 0)
            super.getDrops(drops, world, pos, state, fortune);
    }

    @Override
    public ElectricBehaviour getBehaviour(World world, BlockPos pos, IBlockState state) {
        var at = state.getValue(PART) == 0 ? pos : pos.offset(state.getValue(HORIZONTAL_FACING).getOpposite());
        return BlockEntityBehaviour.get(world, at, ElectricBehaviour.TYPE);
    }

    @Override
    public EnumFacing.Axis getRotationAxis(IBlockState state) {
        return state.getValue(HORIZONTAL_FACING).rotateY().getAxis();
    }

    @Override
    public boolean hasShaftTowards(World world, BlockPos pos, IBlockState state, EnumFacing face) {
        if(state.getValue(PART) == 1)
            return false;
        return getRotationAxis(state) == face.getAxis();
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return true;
    }

    @Override
    public boolean onWrenched(World world, BlockPos pos, IBlockState state, EnumFacing side, float hitX, float hitY, float hitZ) {
        return false;
    }

    @Override
    public boolean onSneakWrenched(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        if(world.isRemote) return true;
        var main = state.getValue(PART) == 0 ? pos : pos.offset(state.getValue(HORIZONTAL_FACING).getOpposite());
        var mainState = world.getBlockState(main);
        if(mainState.getBlock() != this) return false;
        return super.onSneakWrenched(world, main, mainState, player);
    }
}
