/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.transformer;

import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.patryk3211.powergrid.base.CustomProperties;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.ITerminalPlacement;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.utility.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;

/** 1x1 transformer (wrench a single transformer core): 4 terminals, up to 60 turns. */
public class TransformerSmallBlock extends TransformerBlock {
    public static final PropertyEnum<EnumFacing.Axis> HORIZONTAL_AXIS = CustomProperties.HORIZONTAL_AXIS;

    private static final TerminalBoundingBox Z_TERMINAL_1 = new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 1, 13, 2, 4, 16, 5);
    private static final TerminalBoundingBox Z_TERMINAL_2 = new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 1, 13, 11, 4, 16, 14);
    private static final TerminalBoundingBox Z_TERMINAL_3 = new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 12, 13, 2, 15, 16, 5);
    private static final TerminalBoundingBox Z_TERMINAL_4 = new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 12, 13, 11, 15, 16, 14);

    private static final TerminalBoundingBox X_TERMINAL_1 = Z_TERMINAL_1.rotateAroundY(Rotation.CLOCKWISE_90);
    private static final TerminalBoundingBox X_TERMINAL_2 = Z_TERMINAL_2.rotateAroundY(Rotation.CLOCKWISE_90);
    private static final TerminalBoundingBox X_TERMINAL_3 = Z_TERMINAL_3.rotateAroundY(Rotation.CLOCKWISE_90);
    private static final TerminalBoundingBox X_TERMINAL_4 = Z_TERMINAL_4.rotateAroundY(Rotation.CLOCKWISE_90);

    private static final VoxelShape SHAPE_Z = VoxelShape.box(2, 0, 0, 14, 14, 16)
            .or(Z_TERMINAL_1.getShape(), Z_TERMINAL_2.getShape(), Z_TERMINAL_3.getShape(), Z_TERMINAL_4.getShape());
    private static final VoxelShape SHAPE_X = VoxelShape.box(0, 0, 2, 16, 14, 14)
            .or(X_TERMINAL_1.getShape(), X_TERMINAL_2.getShape(), X_TERMINAL_3.getShape(), X_TERMINAL_4.getShape());

    public TransformerSmallBlock() {
        super(60);
        setDefaultState(getDefaultState().withProperty(COILS, 0));
        setShape(state -> state.getValue(HORIZONTAL_AXIS) == EnumFacing.Axis.X ? SHAPE_X : SHAPE_Z);
        tile(TransformerSmallBlockEntity::new);
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HORIZONTAL_AXIS);
        builder.add(COILS);
    }

    @Nullable
    @Override
    public TransformerBlockEntity getBlockEntity(World world, BlockPos pos, IBlockState state) {
        return world.getTileEntity(pos) instanceof TransformerBlockEntity t ? t : null;
    }

    @Override
    protected boolean isInitiator(BlockPos pos, IBlockState state, BlockPos initiator) {
        return pos.equals(initiator);
    }

    @Override
    public int terminalCount() {
        return 4;
    }

    @Override
    public ITerminalPlacement terminal(IBlockState state, int index) {
        boolean x = state.getValue(HORIZONTAL_AXIS) == EnumFacing.Axis.X;
        return switch(index) {
            case 0 -> x ? X_TERMINAL_1 : Z_TERMINAL_1;
            case 1 -> x ? X_TERMINAL_2 : Z_TERMINAL_2;
            case 2 -> x ? X_TERMINAL_3 : Z_TERMINAL_3;
            case 3 -> x ? X_TERMINAL_4 : Z_TERMINAL_4;
            default -> null;
        };
    }
}
