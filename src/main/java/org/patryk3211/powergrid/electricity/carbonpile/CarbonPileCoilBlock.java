/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.carbonpile;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.collections.PGRegistry;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.utility.VoxelShape;

/** Carbon pile regulator base: coal blocks stacked on it become a carbon pile whose resistance the coil current squeezes. */
public class CarbonPileCoilBlock extends HorizontalElectricBlock {
    private static final TerminalBoundingBox[] TERMINALS = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 4, 1, 1, 7, 3, 2),
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 9, 1, 1, 12, 3, 2),
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 0, 13, 6, 1, 15, 10),
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 15, 13, 6, 16, 15, 10)
    };

    private static final VoxelShape SHAPE = VoxelShape.box(2, 0, 2, 14, 12, 14).or(VoxelShape.box(1, 12, 1, 15, 16, 15));

    public CarbonPileCoilBlock() {
        super(Material.IRON);
        setHardness(1.5f);
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS, SHAPE));
        tile(CarbonPileCoilBlockEntity::new);
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        var player = !ctx.isSneaking() ? ctx.getHorizontalDirection().getOpposite() : ctx.getHorizontalDirection();
        return getDefaultState().withProperty(HORIZONTAL_FACING, player);
    }

    public static int maxSize() {
        return ModdedConfigs.server().electricity.carbonPileMaxHeight.get();
    }

    /** upstream tag powergrid:carbon_pile_block (coal block) */
    public static boolean isPileMaterial(IBlockState state) {
        return state.getBlock() == Blocks.COAL_BLOCK;
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        super.onBlockAdded(world, pos, state);
        neighborChanged(state, world, pos, Blocks.AIR, pos.up());
    }

    @Override
    public void neighborChanged(IBlockState state, World level, BlockPos pos, Block neighborBlock, BlockPos neighborPos) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos);
        if(level.isRemote || !neighborPos.equals(pos.up()))
            return;
        if(isPileMaterial(level.getBlockState(neighborPos))) {
            // Make stack into pile
            var topPos = neighborPos;
            int size = 1;
            while(isPileMaterial(level.getBlockState(topPos)) && size <= maxSize()) {
                topPos = topPos.up();
                ++size;
            }
            topPos = topPos.down();
            var pile = PGRegistry.block("carbon_pile");
            var baseState = pile.getDefaultState();
            level.setBlockState(topPos, baseState.withProperty(CarbonPileBlock.TOP, true), 3);
            for(var current = topPos.down(); !current.equals(pos); current = current.down())
                level.setBlockState(current, baseState.withProperty(CarbonPileBlock.TOP, false), 3);
        }
        if(level.getTileEntity(pos) instanceof CarbonPileCoilBlockEntity be)
            be.pileChanged();
    }
}
