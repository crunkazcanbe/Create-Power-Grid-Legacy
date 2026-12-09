/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * upstream SwitchBlock + SurfaceSwitchBlock in one class. FACING x ROTATION x OPEN = 48 states, so ROTATION lives in the
 * tile entity (read back in getActualState) and FACING + OPEN are metadata.
 */
package org.patryk3211.powergrid.electricity.electricswitch;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import nl.melonstudios.create.item.ItemWrench;
import org.patryk3211.powergrid.base.CustomProperties;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.utility.VoxelShape;
import org.patryk3211.powergrid.utility.VoxelShaper;

import java.util.List;

public abstract class SwitchBlock extends ElectricBlock {
    public static final PropertyBool OPEN = CustomProperties.OPEN;
    public static final PropertyDirection FACING = CustomProperties.FACING;
    public static final PropertyInteger ROTATION = CustomProperties.ROTATION_4;

    protected float maxVoltage = 200f;
    protected boolean isButton = false;

    public SwitchBlock(Material material) {
        super(material);
        setDefaultState(getDefaultState().withProperty(OPEN, true));
        tile(SwitchBlockEntity::new);
    }

    public static BlockStateTerminalCollection switchDownTerminals(Block block, TerminalBoundingBox[] terminals, VoxelShape downShape) {
        var shapers = new VoxelShaper[] {
                VoxelShaper.forDirectional(downShape, EnumFacing.DOWN),
                VoxelShaper.forDirectional(downShape.rotate(EnumFacing.Axis.Y, 90), EnumFacing.DOWN),
                VoxelShaper.forDirectional(downShape.rotate(EnumFacing.Axis.Y, 180), EnumFacing.DOWN),
                VoxelShaper.forDirectional(downShape.rotate(EnumFacing.Axis.Y, 270), EnumFacing.DOWN)
        };
        return BlockStateTerminalCollection.builder(block)
                .forAllStatesExcept(state -> BlockStateTerminalCollection.each(terminals,
                        terminal -> {
                            var facing = state.getValue(FACING);
                            terminal = switch(facing) {
                                case DOWN -> terminal;
                                case UP -> terminal.rotateAroundX(180);
                                case EAST -> terminal.rotateAroundZ(-90);
                                case WEST -> terminal.rotateAroundZ(90);
                                case NORTH -> terminal.rotateAroundZ(90).rotateAroundY(90);
                                case SOUTH -> terminal.rotateAroundZ(90).rotateAroundY(-90);
                            };
                            int rotation = state.getValue(ROTATION);
                            if(facing == EnumFacing.SOUTH) {
                                terminal = terminal.rotate(facing.getAxis(), -(90 * rotation - 90));
                            } else if(facing == EnumFacing.EAST) {
                                terminal = terminal.rotate(facing.getAxis(), 180 - (90 * rotation - 90));
                            } else {
                                terminal = terminal.rotate(facing.getAxis(), 90 * rotation - 90);
                            }
                            return terminal;
                        }), OPEN)
                .withShapeMapper(state -> {
                    var facing = state.getValue(FACING);
                    int rotation = state.getValue(ROTATION);
                    if(facing.getAxis() == EnumFacing.Axis.Y)
                        rotation = (rotation + 1) % 4;
                    return shapers[rotation].get(facing);
                })
                .build();
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING);
        builder.add(ROTATION);
        builder.add(OPEN);
    }

    @Override
    protected boolean isMetaProperty(IProperty<?> p) {
        return p != ROTATION;
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        TileEntity te = world.getTileEntity(pos);
        if(te instanceof SwitchBlockEntity s)
            return state.withProperty(ROTATION, s.getRotation4() & 3);
        return state;
    }

    public boolean isButton() {
        return isButton;
    }

    static int placementRotation(PlaceContext ctx) {
        var facing = ctx.getClickedFace().getOpposite();
        int rotation = 0;
        if(facing.getAxis() == EnumFacing.Axis.Y)
            rotation = ctx.getHorizontalDirection().getHorizontalIndex() + 3;
        if(ctx.isSneaking())
            rotation += 3;
        return rotation % 4;
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        return getDefaultState().withProperty(FACING, ctx.getClickedFace().getOpposite());
    }

    @Override
    public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack) {
        super.onBlockPlacedBy(world, pos, state, placer, stack);
        if(world.getTileEntity(pos) instanceof SwitchBlockEntity s)
            s.setRotation4(placementRotation(new PlaceContext(world, pos, state.getValue(FACING).getOpposite(), .5f, .5f, .5f, placer)));
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
        if(hand != EnumHand.MAIN_HAND)
            return false;
        var actual = state.getActualState(world, pos);
        if(terminalAt(actual, new Vec3d(hitX, hitY, hitZ)) != null)
            return false;
        if(player.isSneaking())
            return false;
        boolean wrench = player.getHeldItem(hand).getItem() instanceof ItemWrench;
        if(!wrench) {
            var isOpen = !state.getValue(OPEN);
            if(!isButton) {
                world.setBlockState(pos, state.withProperty(OPEN, isOpen), 3);
                if(!world.isRemote && world.getTileEntity(pos) instanceof SwitchBlockEntity be)
                    be.setState(!isOpen);
                useSound(world, pos, isOpen);
            } else {
                if(!isOpen) {
                    world.setBlockState(pos, state.withProperty(OPEN, false), 3);
                    useSound(world, pos, false);
                }
                if(!world.isRemote && world.getTileEntity(pos) instanceof SwitchBlockEntity be)
                    be.setState(true);
            }
            return true;
        } else if(isButton) {
            if(!world.isRemote && world.getTileEntity(pos) instanceof SwitchBlockEntity be) {
                be.setNormallyClosed(!be.isNormallyClosed());
                be.setState(false);
                player.sendStatusMessage(org.patryk3211.powergrid.utility.Lang.translate("gui.button_overlay.mode")
                        .add(org.patryk3211.powergrid.utility.Lang.translate("gui.button_overlay." + (be.isNormallyClosed() ? "nc" : "no"))).component(), true);
            }
            return true;
        }
        return false;
    }

    public void useSound(World world, BlockPos pos, boolean open) {
    }

    public float getMaxVoltage() {
        return maxVoltage;
    }

    @Override
    public boolean onWrenched(World world, BlockPos pos, IBlockState state, EnumFacing side, float hitX, float hitY, float hitZ) {
        if(isButton)
            return false;   // the wrench toggles NO / NC on buttons (onBlockActivated)
        if(side.getAxis() == state.getValue(FACING).getAxis() && world.getTileEntity(pos) instanceof SwitchBlockEntity s) {
            if(!world.isRemote) {
                s.setRotation4((s.getRotation4() + 1) & 3);
                world.notifyBlockUpdate(pos, state, state, 3);
            }
            return true;
        }
        return false;
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rot) {
        return state.withProperty(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
        return state.withRotation(mirrorIn.toRotation(state.getValue(FACING)));
    }
}
