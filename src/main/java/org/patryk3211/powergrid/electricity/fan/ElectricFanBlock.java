/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.fan;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.electricity.base.DirectionalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.utility.VoxelShape;
import org.patryk3211.powergrid.utility.VoxelShaper;

public class ElectricFanBlock extends DirectionalElectricBlock {
    private static final TerminalBoundingBox[] UP_TERMINALS = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 4.5, 1, 6.5, 6.5, 3, 9.5).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.NEGATIVE, 9.5, 1, 6.5, 11.5, 3, 9.5).withColor(IDecoratedTerminal.BLUE)
    };

    private static final VoxelShape SHAPE_UP = VoxelShape.box(0, 4, 0, 16, 12, 16).or(VoxelShape.box(5.5, 2, 5.5, 10.5, 4, 10.5));

    public ElectricFanBlock() {
        super(Material.ROCK);
        var shaper = VoxelShaper.forDirectional(SHAPE_UP, EnumFacing.UP);
        setTerminalCollection(BlockStateTerminalCollection
                .builder(this)
                .forAllStates(state -> BlockStateTerminalCollection.each(UP_TERMINALS, terminal -> switch(state.getValue(FACING)) {
                    case UP -> terminal;
                    case DOWN -> terminal.rotateAroundX(180);
                    case NORTH -> terminal.rotateAroundX(90);
                    case SOUTH -> terminal.rotateAroundX(90).rotateAroundY(180);
                    case EAST -> terminal.rotateAroundX(90).rotateAroundY(90);
                    case WEST -> terminal.rotateAroundX(90).rotateAroundY(-90);
                }))
                .withShapeMapper(state -> shaper.get(state.getValue(FACING)))
                .build());
        tile(ElectricFanBlockEntity::new);
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        var preferred = ctx.getNearestLookingDirection();
        return getDefaultState().withProperty(FACING, ctx.isSneaking() ? preferred : preferred.getOpposite());
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        TileEntity te = world.getTileEntity(pos);
        if(te instanceof ElectricFanBlockEntity fan)
            fan.blockInFrontChanged();
    }
}
