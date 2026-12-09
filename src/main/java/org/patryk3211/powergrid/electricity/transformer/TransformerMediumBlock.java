/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * COILS (visual only) comes from the main part's tile entity (AXIS x PART x COILS = 24 states > 16 metadata values).
 */
package org.patryk3211.powergrid.electricity.transformer;

import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.patryk3211.powergrid.base.CustomProperties;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.ITerminalPlacement;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.utility.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;

/** 2x2 transformer (wrench a 2x2 wall of transformer cores): terminals on the two top blocks, up to 240 turns. */
public class TransformerMediumBlock extends TransformerBlock {
    public static final PropertyEnum<EnumFacing.Axis> HORIZONTAL_AXIS = CustomProperties.HORIZONTAL_AXIS;
    public static final PropertyInteger PART = PropertyInteger.create("part", 0, 3);

    public static final TerminalBoundingBox TERMINAL_Z_1 = new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 1, 14, 6, 5, 16, 10);
    public static final TerminalBoundingBox TERMINAL_Z_2 = new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 11, 14, 6, 15, 16, 10);

    public static final TerminalBoundingBox TERMINAL_X_1 = TERMINAL_Z_1.rotateAroundY(Rotation.CLOCKWISE_90);
    public static final TerminalBoundingBox TERMINAL_X_2 = TERMINAL_Z_2.rotateAroundY(Rotation.CLOCKWISE_90);

    public static final VoxelShape SHAPE_Z_BOTTOM = VoxelShape.box(2, 0, 0, 14, 16, 16);
    public static final VoxelShape SHAPE_X_BOTTOM = VoxelShape.box(0, 0, 2, 16, 16, 14);
    public static final VoxelShape SHAPE_Z_TOP = VoxelShape.box(2, 0, 0, 14, 12, 16).or(TERMINAL_Z_1.getShape(), TERMINAL_Z_2.getShape());
    public static final VoxelShape SHAPE_X_TOP = VoxelShape.box(0, 0, 2, 16, 12, 14).or(TERMINAL_X_1.getShape(), TERMINAL_X_2.getShape());

    public TransformerMediumBlock() {
        super(240);
        setDefaultState(getDefaultState().withProperty(COILS, 0));
        setShape(state -> {
            boolean top = state.getValue(PART) >= 2;
            boolean x = state.getValue(HORIZONTAL_AXIS) == EnumFacing.Axis.X;
            return top ? (x ? SHAPE_X_TOP : SHAPE_Z_TOP) : (x ? SHAPE_X_BOTTOM : SHAPE_Z_BOTTOM);
        });
        tile(TransformerMediumBlockEntity::new);
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HORIZONTAL_AXIS);
        builder.add(PART);
        builder.add(COILS);
    }

    @Override
    protected boolean isMetaProperty(IProperty<?> p) {
        return p != COILS;
    }

    /** offset of this part from part 0 */
    static BlockPos mainPos(BlockPos pos, IBlockState state) {
        var axis = state.getValue(HORIZONTAL_AXIS);
        var plus = EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, axis);
        return switch(state.getValue(PART)) {
            case 0 -> pos;
            case 1 -> pos.offset(plus, -1);
            case 2 -> pos.down();
            default -> pos.offset(plus, -1).down();
        };
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        var te = world.getTileEntity(mainPos(pos, state));
        if(te instanceof TransformerMediumBlockEntity be)
            return state.withProperty(COILS, be.coilCount());
        return state;
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        super.breakBlock(world, pos, state);
        if(world.isRemote)
            return;
        var main = mainPos(pos, state);
        var plus = EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, state.getValue(HORIZONTAL_AXIS));
        for(var p : new BlockPos[]{main, main.offset(plus), main.up(), main.offset(plus).up()})
            if(!p.equals(pos) && world.getBlockState(p).getBlock() == this)
                world.destroyBlock(p, true);
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        super.neighborChanged(state, world, pos, blockIn, fromPos);
        if(world.isRemote)
            return;
        var main = mainPos(pos, state);
        var plus = EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, state.getValue(HORIZONTAL_AXIS));
        int i = 0;
        for(var p : new BlockPos[]{main, main.offset(plus), main.up(), main.offset(plus).up()}) {
            var s = world.getBlockState(p);
            if(s.getBlock() != this || s.getValue(PART) != i || s.getValue(HORIZONTAL_AXIS) != state.getValue(HORIZONTAL_AXIS)) {
                world.setBlockToAir(pos);
                return;
            }
            i++;
        }
    }

    @Override
    public int terminalCount() {
        return 4;
    }

    @Override
    public ITerminalPlacement terminal(IBlockState state, int index) {
        var part = state.getValue(PART);
        if(part == 0 || part == 1) {
            // Bottom parts have no terminals
            return null;
        }
        boolean x = state.getValue(HORIZONTAL_AXIS) == EnumFacing.Axis.X;
        return switch(index) {
            case 0, 2 -> x ? TERMINAL_X_1 : TERMINAL_Z_1;
            case 1, 3 -> x ? TERMINAL_X_2 : TERMINAL_Z_2;
            default -> null;
        };
    }

    @Override
    public int terminalIndexAt(IBlockState state, Vec3d pos) {
        var index = super.terminalIndexAt(state, pos);
        if(index >= 0) {
            // Part 2 gets indices 0/1; part 3 gets 2/3 so one block entity holds all four.
            if(state.getValue(PART) == 3)
                return index % 2 + 2;
            return index % 2;
        }
        return index;
    }

    @Override
    public boolean onWrenched(World world, BlockPos pos, IBlockState state, EnumFacing side, float hitX, float hitY, float hitZ) {
        return false;
    }

    @Override
    public boolean onSneakWrenched(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        if(world.isRemote)
            return true;
        var main = mainPos(pos, state);
        var plus = EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, state.getValue(HORIZONTAL_AXIS));
        var te = getBlockEntity(world, pos, state);
        int turns = 0;
        if(te != null) {
            if(te.hasPrimary()) turns += te.getPrimary().getTurns();
            if(te.hasSecondary()) turns += te.getSecondary().getTurns();
            te.primaryCoil.clear();
            te.secondaryCoil.clear();
        }
        int cores = 0;
        for(var p : new BlockPos[]{main, main.offset(plus), main.up(), main.offset(plus).up()})
            if(world.getBlockState(p).getBlock() == this) { world.setBlockToAir(p); cores++; }
        if(!player.isCreative()) {
            player.inventory.addItemStackToInventory(new ItemStack(org.patryk3211.powergrid.collections.PGRegistry.item("transformer_core"), cores));
            var wire = org.patryk3211.powergrid.collections.PGRegistry.item("wire");
            for(; turns > 0; turns -= 64)
                player.inventory.addItemStackToInventory(new ItemStack(wire, Math.min(turns, 64)));
        }
        return true;
    }

    @Nullable
    @Override
    public TransformerBlockEntity getBlockEntity(World world, BlockPos pos, IBlockState state) {
        // Block entity is held by part 0
        return world.getTileEntity(mainPos(pos, state)) instanceof TransformerBlockEntity t ? t : null;
    }

    @Override
    protected boolean isInitiator(BlockPos pos, IBlockState state, BlockPos initiator) {
        // Initiator can either be part 2 or 3 since they have the terminals.
        var main = mainPos(pos, state);
        var plus = EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, state.getValue(HORIZONTAL_AXIS));
        return initiator.equals(main.up()) || initiator.equals(main.offset(plus).up());
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return true;
    }
}
