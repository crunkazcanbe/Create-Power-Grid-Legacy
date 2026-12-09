/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.light.fixture;

import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.patryk3211.powergrid.base.CustomProperties;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.electricity.base.DirectionalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.electricity.light.bulb.LightBulb;
import org.patryk3211.powergrid.utility.VoxelShape;
import org.patryk3211.powergrid.utility.VoxelShaper;

import java.util.List;

public class LightFixtureBlock extends DirectionalElectricBlock {
    public static final PropertyInteger POWER = PropertyInteger.create("power", 0, 2);
    public static final PropertyBool ALONG_FIRST_AXIS = CustomProperties.ALONG_FIRST_AXIS;

    private static final TerminalBoundingBox[] UP_TERMINALS = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 2.5, 1.5, 6.5, 4.5, 3.5, 9.5),
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 11.5, 1.5, 6.5, 13.5, 3.5, 9.5)
    };

    private static final VoxelShape SHAPE_UP = VoxelShape.box(3.5, 0, 3.5, 12.5, 3, 12.5);

    /** where the bulb model sits (upstream setBulbModelOffset(0, 3/16, 0)) */
    public final float modelOffsetY = 3 / 16f;

    public LightFixtureBlock() {
        super(Material.IRON);
        setDefaultState(getDefaultState().withProperty(POWER, 0));
        var shaper = VoxelShaper.forDirectional(SHAPE_UP, EnumFacing.UP);
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStatesExcept(state -> BlockStateTerminalCollection.each(UP_TERMINALS, terminal -> {
                    var facing = state.getValue(FACING);
                    terminal = switch(facing) {
                        case UP -> terminal;
                        case DOWN -> terminal.rotateAroundX(180);
                        case NORTH -> terminal.rotateAroundX(90);
                        case SOUTH -> terminal.rotateAroundX(90).rotateAroundY(180);
                        case EAST -> terminal.rotateAroundX(90).rotateAroundY(90);
                        case WEST -> terminal.rotateAroundX(90).rotateAroundY(-90);
                    };
                    if(!state.getValue(ALONG_FIRST_AXIS)) {
                        terminal = terminal.rotate(facing.getAxis(), 90);
                    }
                    return terminal;
                }), POWER)
                .withShapeMapper(state -> shaper.get(state.getValue(FACING)))
                .build());
        tile(LightFixtureBlockEntity::new);
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(POWER);
        builder.add(ALONG_FIRST_AXIS);
    }

    @Override
    protected boolean isMetaProperty(IProperty<?> p) {
        return p != POWER;
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        TileEntity te = world.getTileEntity(pos);
        if(te instanceof LightFixtureBlockEntity f)
            return state.withProperty(POWER, Math.max(0, Math.min(2, f.getPowerLevel())));
        return state;
    }

    @Override
    public int getLightValue(IBlockState state, IBlockAccess world, BlockPos pos) {
        TileEntity te = world.getTileEntity(pos);
        if(te instanceof LightFixtureBlockEntity f) {
            return switch(f.getPowerLevel()) {
                case 1 -> LightBulb.LIGHT_LEVEL_LOW_POWER;
                case 2 -> LightBulb.LIGHT_LEVEL_FULL_POWER;
                default -> 0;
            };
        }
        return 0;
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        var facing = ctx.getClickedFace();
        boolean along = true;
        if(facing.getAxis() == EnumFacing.Axis.Y) {
            var player = ctx.getHorizontalDirection();
            if(player.getAxis() == EnumFacing.Axis.X)
                along = false;
        }
        return getDefaultState()
                .withProperty(FACING, facing)
                .withProperty(ALONG_FIRST_AXIS, along);
    }

    @Override
    public IBlockState getRotatedBlockState(IBlockState state, EnumFacing face) {
        if(face.getAxis() == state.getValue(FACING).getAxis())
            return state.cycleProperty(ALONG_FIRST_AXIS);
        return super.getRotatedBlockState(state, face);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float hx, float hy, float hz) {
        if(hand != EnumHand.MAIN_HAND)
            return false;
        var stack = player.getHeldItem(hand);
        TileEntity te = world.getTileEntity(pos);
        if(!(te instanceof AbstractLightFixtureBlockEntity be))
            return false;
        if(stack.isEmpty() || stack.getItem() instanceof LightBulb) {
            if(stack.isEmpty() && be.getBulbState() == null)
                return false;
            be.replaceBulb(player, hand, stack);
            return true;
        } else if(stack.getItem() == Items.DYE) {
            return be.setColor(EnumDyeColor.byDyeDamage(stack.getMetadata()));
        }
        return false;
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        TileEntity te = world.getTileEntity(pos);
        if(te instanceof AbstractLightFixtureBlockEntity f && !world.isRemote) {
            var bulb = f.getBulbState();
            if(bulb != null && !bulb.isBurned())
                spawnAsEntity(world, pos, bulb.toStack());
        }
        super.breakBlock(world, pos, state);
    }
}
