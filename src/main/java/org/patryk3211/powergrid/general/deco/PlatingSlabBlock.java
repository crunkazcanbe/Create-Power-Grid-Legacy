package org.patryk3211.powergrid.general.deco;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.*;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import java.util.Locale;
import java.util.Random;

/** one-block slab with a 1.20 style "type" (bottom / top / double); the item merges two halves into a double slab */
public class PlatingSlabBlock extends Block {
    public enum Type implements IStringSerializable {
        BOTTOM, TOP, DOUBLE;
        @Override public String getName() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final PropertyEnum<Type> TYPE = PropertyEnum.create("type", Type.class);
    private static final AxisAlignedBB BOTTOM = new AxisAlignedBB(0, 0, 0, 1, .5, 1), TOP = new AxisAlignedBB(0, .5, 0, 1, 1, 1);

    public PlatingSlabBlock() {
        super(Material.IRON);
        setHardness(2f);
        setResistance(6f);
        setSoundType(SoundType.METAL);
        setHarvestLevel("pickaxe", 0);
        setDefaultState(blockState.getBaseState().withProperty(TYPE, Type.BOTTOM));
        useNeighborBrightness = true;
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, TYPE); }
    @Override public int getMetaFromState(IBlockState s) { return s.getValue(TYPE).ordinal(); }
    @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(TYPE, Type.values()[Math.min(m, 2)]); }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) {
        return switch (s.getValue(TYPE)) { case BOTTOM -> BOTTOM; case TOP -> TOP; default -> FULL_BLOCK_AABB; };
    }

    @Override public boolean isOpaqueCube(IBlockState s) { return s.getValue(TYPE) == Type.DOUBLE; }
    @Override public boolean isFullCube(IBlockState s) { return s.getValue(TYPE) == Type.DOUBLE; }
    @Override public int quantityDropped(IBlockState s, int fortune, Random r) { return s.getValue(TYPE) == Type.DOUBLE ? 2 : 1; }
    @Override public int damageDropped(IBlockState s) { return 0; }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) {
        Type t = s.getValue(TYPE);
        if (t == Type.DOUBLE) return BlockFaceShape.SOLID;
        if (f == EnumFacing.UP && t == Type.TOP || f == EnumFacing.DOWN && t == Type.BOTTOM) return BlockFaceShape.SOLID;
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    public boolean doesSideBlockRendering(IBlockState s, IBlockAccess w, BlockPos p, EnumFacing f) {
        Type t = s.getValue(TYPE);
        return t == Type.DOUBLE || f == EnumFacing.UP && t == Type.TOP || f == EnumFacing.DOWN && t == Type.BOTTOM;
    }

    @Override
    public IBlockState getStateForPlacement(World w, BlockPos p, EnumFacing face, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) {
        boolean top = face == EnumFacing.DOWN || face != EnumFacing.UP && hy > .5;
        return getDefaultState().withProperty(TYPE, top ? Type.TOP : Type.BOTTOM);
    }

    public static class Item extends ItemBlock {
        public Item(Block b) { super(b); }

        @Override
        public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing face, float hx, float hy, float hz) {
            ItemStack stack = player.getHeldItem(hand);
            IBlockState s = world.getBlockState(pos);
            if (s.getBlock() == block && s.getValue(TYPE) != Type.DOUBLE
                    && (face == EnumFacing.UP && s.getValue(TYPE) == Type.BOTTOM || face == EnumFacing.DOWN && s.getValue(TYPE) == Type.TOP)) {
                if (!world.isRemote) {
                    world.setBlockState(pos, s.withProperty(TYPE, Type.DOUBLE), 3);
                    world.playSound(null, pos, SoundEvents.BLOCK_METAL_PLACE, SoundCategory.BLOCKS, 1, 1);
                    if (!player.isCreative()) stack.shrink(1);
                }
                return EnumActionResult.SUCCESS;
            }
            BlockPos n = pos.offset(face);
            IBlockState ns = world.getBlockState(n);
            if (ns.getBlock() == block && ns.getValue(TYPE) != Type.DOUBLE) {
                if (!world.isRemote) {
                    world.setBlockState(n, ns.withProperty(TYPE, Type.DOUBLE), 3);
                    world.playSound(null, n, SoundEvents.BLOCK_METAL_PLACE, SoundCategory.BLOCKS, 1, 1);
                    if (!player.isCreative()) stack.shrink(1);
                }
                return EnumActionResult.SUCCESS;
            }
            return super.onItemUse(player, world, pos, hand, face, hx, hy, hz);
        }
    }
}
