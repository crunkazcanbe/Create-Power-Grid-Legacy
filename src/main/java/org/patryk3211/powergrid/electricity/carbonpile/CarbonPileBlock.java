/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.carbonpile;

import net.minecraft.block.Block;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.patryk3211.powergrid.collections.PGRegistry;
import org.patryk3211.powergrid.utility.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Random;

/** A coal block inside a carbon pile (top one carries the trim value box and the pile's temperature). Drops coal blocks. */
public class CarbonPileBlock extends Block implements ITileEntityProvider {
    public static final PropertyBool TOP = PropertyBool.create("top");

    private static final VoxelShape SHAPE_MIDDLE = VoxelShape.box(2, 0, 2, 14, 16, 14);
    private static final VoxelShape SHAPE_TOP = VoxelShape.box(2, 0, 2, 14, 8, 14).or(VoxelShape.box(4, 8, 4, 12, 12, 12));

    public CarbonPileBlock() {
        super(Material.ROCK);
        setHardness(5.0f);
        setResistance(6f);
        setHarvestLevel("pickaxe", 0);
        setDefaultState(blockState.getBaseState().withProperty(TOP, true));
    }

    @Override
    protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, TOP); }
    @Override
    public int getMetaFromState(IBlockState state) { return state.getValue(TOP) ? 1 : 0; }
    @Override
    public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(TOP, (meta & 1) != 0); }

    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return (state.getValue(TOP) ? SHAPE_TOP : SHAPE_MIDDLE).bounds();
    }

    @Override
    public void addCollisionBoxToList(IBlockState state, World world, BlockPos pos, AxisAlignedBB entityBox, List<AxisAlignedBB> out, @Nullable Entity entity, boolean actual) {
        for(AxisAlignedBB b : (state.getValue(TOP) ? SHAPE_TOP : SHAPE_MIDDLE).boxes)
            addCollisionBoxToList(pos, entityBox, out, b);
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return Item.getItemFromBlock(Blocks.COAL_BLOCK);
    }

    @Override
    public ItemStack getPickBlock(IBlockState state, RayTraceResult target, World world, BlockPos pos, EntityPlayer player) {
        return new ItemStack(Blocks.COAL_BLOCK);
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return state.getValue(TOP);
    }

    @Nullable
    @Override
    public TileEntity createNewTileEntity(World worldIn, int meta) {
        return (meta & 1) != 0 ? new CarbonPileBlockEntity() : null;
    }

    @Override
    public void neighborChanged(IBlockState state, World level, BlockPos pos, Block neighborBlock, BlockPos neighborPos) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos);
        if(level.isRemote)
            return;
        // We only care about changes in the Y axis
        if(pos.getX() != neighborPos.getX() || pos.getZ() != neighborPos.getZ())
            return;
        var current = pos;
        int size = 0;
        while(level.getBlockState(current).getBlock() == this) {
            current = current.down();
            ++size;
        }
        var hasBase = level.getBlockState(current).getBlock() == PGRegistry.block("carbon_pile_coil");
        if(!hasBase) {
            // Deconstruct
            current = current.up();
            while(level.getBlockState(current).getBlock() == this) {
                level.setBlockState(current, Blocks.COAL_BLOCK.getDefaultState(), 3);
                current = current.up();
            }
            return;
        }
        var base = current;
        if(state.getValue(TOP)) {
            // Try to extend the pile
            current = pos.up();
            var baseState = getDefaultState();
            while(CarbonPileCoilBlock.isPileMaterial(level.getBlockState(current)) && size < CarbonPileCoilBlock.maxSize()) {
                ++size;
                level.setBlockState(current, baseState.withProperty(TOP, true), 3);
                level.setBlockState(current.down(), baseState.withProperty(TOP, false), 3);
                current = current.up();
            }
        } else {
            // Check if there is a pile above
            if(level.getBlockState(pos.up()).getBlock() != this) {
                level.setBlockState(pos, state.withProperty(TOP, true), 3);
            }
        }
        if(level.getTileEntity(base) instanceof CarbonPileCoilBlockEntity coil)
            coil.pileChanged();
    }
}
