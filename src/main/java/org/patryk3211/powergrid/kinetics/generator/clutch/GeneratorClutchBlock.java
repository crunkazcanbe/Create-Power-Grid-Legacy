/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.generator.clutch;

import net.minecraft.block.Block;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import nl.melonstudios.create.block.BlockKineticDirectionalBase;
import nl.melonstudios.create.util.interfaces.IRotate;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.kinetics.generator.IRotorAssemblyPart;
import org.patryk3211.powergrid.kinetics.generator.rotor.RotorBehaviour;

import javax.annotation.Nullable;

/**
 * Generator clutch: FACING is the Create shaft input; the opposite side joins the rotor assembly. Generator mode drives
 * the rotor towards the shaft speed; motor mode turns the rotor's spin back into Create rotation. Redstone weakens the
 * coupling (15 = decoupled); comparators read the load.
 */
public class GeneratorClutchBlock extends BlockKineticDirectionalBase implements ITileEntityProvider, IRotorAssemblyPart {
    public static final PropertyBool POWERED = PropertyBool.create("powered");

    public GeneratorClutchBlock() {
        super(Material.IRON, MapColor.IRON);
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING, POWERED);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getIndex() | (state.getValue(POWERED) ? 8 : 0);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(FACING, EnumFacing.VALUES[(meta & 7) % 6]).withProperty(POWERED, (meta & 8) != 0);
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer, EnumHand hand) {
        EnumFacing f = null;
        for(EnumFacing side : EnumFacing.VALUES) {
            IBlockState s = world.getBlockState(pos.offset(side));
            if(s.getBlock() instanceof IRotate r && !(s.getBlock() instanceof GeneratorClutchBlock) && r.hasShaftTowards(world, pos.offset(side), s, side.getOpposite())) {
                if(f != null && f != side) { f = null; break; }
                f = side;
            }
        }
        if(f == null) {
            for(EnumFacing side : EnumFacing.VALUES) {
                IBlockState s = world.getBlockState(pos.offset(side));
                if(s.getBlock() instanceof IRotorAssemblyPart a && a.canConnect(s, side.getOpposite())) {
                    if(f != null) { f = null; break; }
                    f = side.getOpposite();
                }
            }
        }
        if(f == null) f = EnumFacing.getDirectionFromEntityLiving(pos, placer);
        if(placer.isSneaking()) f = f.getOpposite();
        return getDefaultState().withProperty(FACING, f).withProperty(POWERED, world.isBlockPowered(pos));
    }

    private static final AxisAlignedBB[] SHAPES = new AxisAlignedBB[6];
    static {
        for(EnumFacing f : EnumFacing.VALUES) {
            // body is the 10 px on the rotor side
            double x1 = 0, y1 = 0, z1 = 0, x2 = 1, y2 = 1, z2 = 1;
            switch(f) {
                case NORTH: z1 = 6 / 16d; break;
                case SOUTH: z2 = 10 / 16d; break;
                case WEST: x1 = 6 / 16d; break;
                case EAST: x2 = 10 / 16d; break;
                case UP: y2 = 10 / 16d; break;
                default: y1 = 6 / 16d;
            }
            SHAPES[f.getIndex()] = new AxisAlignedBB(x1, y1, z1, x2, y2, z2);
        }
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return SHAPES[state.getValue(FACING).getIndex()];
    }

    @Override
    public BlockRenderLayer getRenderLayer() { return BlockRenderLayer.CUTOUT; }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        if(world.isRemote)
            return;
        var powered = world.isBlockPowered(pos);
        if(powered != state.getValue(POWERED))
            world.setBlockState(pos, state.withProperty(POWERED, powered), 2);
        TileEntity te = world.getTileEntity(pos);
        if(te instanceof GeneratorClutchBlockEntity c)
            c.updateStrength(world.getRedstonePowerFromNeighbors(pos));
    }

    @Override
    public boolean onWrenched(World world, BlockPos pos, IBlockState state, EnumFacing side, float hitX, float hitY, float hitZ) {
        boolean r = super.onWrenched(world, pos, state, side, hitX, hitY, hitZ);
        if(r && !world.isRemote) {
            var behaviour = BlockEntityBehaviour.get(world, pos, RotorBehaviour.TYPE);
            if(behaviour != null)
                behaviour.checkConnectivity(null);
        }
        return r;
    }

    @Override
    public EnumFacing.Axis getRotationAxis(IBlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(World world, BlockPos pos, IBlockState state, EnumFacing face) {
        return state.getValue(FACING) == face;
    }

    @Override
    public boolean canConnect(IBlockState state, EnumFacing dir) {
        // Facing side is the kinetic input, opposite is the rotor assembly.
        return state.getValue(FACING) == dir.getOpposite();
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state) {
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        TileEntity te = world.getTileEntity(pos);
        return te instanceof GeneratorClutchBlockEntity c ? c.getRedstoneOutput() : 0;
    }

    @Override
    public float getInertia() {
        return ModdedConfigs.server().kinetics.generatorControls.generatorClutchInertia.getF();
    }

    @Override
    public java.util.List<String> getGoggleInfo(World world, BlockPos pos, IBlockState state) {
        java.util.List<String> l = new java.util.ArrayList<>();
        TileEntity te = world.getTileEntity(pos);
        if(te instanceof GeneratorClutchBlockEntity c) c.addToGoggleTooltip(l, false);
        var k = super.getGoggleInfo(world, pos, state);
        if(!k.isEmpty()) { if(!l.isEmpty()) l.add(""); l.addAll(k); }
        return l;
    }

    @Nullable
    @Override
    public TileEntity createNewTileEntity(World worldIn, int meta) {
        return new GeneratorClutchBlockEntity();
    }
}
