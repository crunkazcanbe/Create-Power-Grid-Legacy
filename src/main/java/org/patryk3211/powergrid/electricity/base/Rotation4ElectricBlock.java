/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * FACING x ROTATION = 24 states > 16 metadata values, so ROTATION is kept in the tile entity (IRotation4Holder) and
 * read back in getActualState.
 */
package org.patryk3211.powergrid.electricity.base;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.patryk3211.powergrid.base.CustomProperties;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.utility.VoxelShape;
import org.patryk3211.powergrid.utility.VoxelShaper;

import java.util.List;

public abstract class Rotation4ElectricBlock extends DirectionalElectricBlock {
    public static final PropertyInteger ROTATION = CustomProperties.ROTATION_4;

    /** the tile entity of a Rotation4 block stores the rotation */
    public interface IRotation4Holder {
        int getRotation4();
        void setRotation4(int rotation);
    }

    public Rotation4ElectricBlock(Material material) {
        super(material);
    }

    public static BlockStateTerminalCollection rotation4DownTerminals(Block block, TerminalBoundingBox[] terminals, VoxelShape downShape) {
        var shapers = new VoxelShaper[] {
                VoxelShaper.forDirectional(downShape, EnumFacing.DOWN),
                VoxelShaper.forDirectional(downShape.rotate(EnumFacing.Axis.Y, 90), EnumFacing.DOWN),
                VoxelShaper.forDirectional(downShape.rotate(EnumFacing.Axis.Y, 180), EnumFacing.DOWN),
                VoxelShaper.forDirectional(downShape.rotate(EnumFacing.Axis.Y, 270), EnumFacing.DOWN)
        };
        return BlockStateTerminalCollection.builder(block)
                .forAllStates(state -> BlockStateTerminalCollection.each(terminals,
                        terminal -> {
                            var facing = state.getValue(FACING);
                            terminal = switch(facing) {
                                case DOWN -> terminal;
                                case UP -> terminal.rotateAroundX(180);
                                case EAST -> terminal.rotateAroundZ(90).rotateAroundY(180);
                                case WEST -> terminal.rotateAroundZ(90);
                                case NORTH -> terminal.rotateAroundZ(90).rotateAroundY(90);
                                case SOUTH -> terminal.rotateAroundZ(90).rotateAroundY(-90);
                            };
                            int rotation = state.getValue(ROTATION);
                            if(facing == EnumFacing.SOUTH) {
                                terminal = terminal.rotate(facing.getAxis(), -(90 * rotation - 90));
                            } else if(facing == EnumFacing.EAST) {
                                terminal = terminal.rotate(facing.getAxis(), -(90 * rotation - 90));
                            } else {
                                terminal = terminal.rotate(facing.getAxis(), 90 * rotation - 90);
                            }
                            return terminal;
                        })
                )
                .withShapeMapper(state -> {
                    var facing = state.getValue(FACING);
                    var rotation = state.getValue(ROTATION);
                    return shapers[rotation].get(facing);
                })
                .build();
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ROTATION);
    }

    @Override
    protected boolean isMetaProperty(IProperty<?> p) {
        return p != ROTATION;
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        TileEntity te = world.getTileEntity(pos);
        if(te instanceof IRotation4Holder h)
            return state.withProperty(ROTATION, h.getRotation4() & 3);
        return state;
    }

    /** rotation the upstream placement logic picks */
    public static int placementRotation(PlaceContext ctx) {
        var facing = ctx.getClickedFace().getOpposite();
        int rotation;
        if(facing.getAxis() == EnumFacing.Axis.Y) {
            rotation = ctx.getHorizontalDirection().getHorizontalIndex();
        } else {
            rotation = 1;
        }
        if(ctx.isSneaking())
            rotation = (rotation + 2) % 4;
        return rotation;
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        return getDefaultState().withProperty(FACING, ctx.getClickedFace().getOpposite());
    }

    @Override
    public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack) {
        super.onBlockPlacedBy(world, pos, state, placer, stack);
        TileEntity te = world.getTileEntity(pos);
        if(te instanceof IRotation4Holder h) {
            EnumFacing clicked = state.getValue(FACING).getOpposite();
            h.setRotation4(placementRotation(new PlaceContext(world, pos, clicked, 0.5f, 0.5f, 0.5f, placer)));
        }
    }

    @Override
    public boolean onWrenched(World world, BlockPos pos, IBlockState state, EnumFacing side, float hitX, float hitY, float hitZ) {
        if(side.getAxis() == state.getValue(FACING).getAxis()) {
            TileEntity te = world.getTileEntity(pos);
            if(te instanceof IRotation4Holder h) {
                if(!world.isRemote) {
                    h.setRotation4((h.getRotation4() + 1) & 3);
                    world.notifyBlockUpdate(pos, state, state, 3);
                }
                return true;
            }
            return false;
        }
        return super.onWrenched(world, pos, state, side, hitX, hitY, hitZ);
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rot) {
        return super.withRotation(state, rot);
    }
}
