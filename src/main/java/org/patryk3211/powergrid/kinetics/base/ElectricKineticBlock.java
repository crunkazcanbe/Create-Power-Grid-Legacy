/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.base;

import org.patryk3211.powergrid.electricity.base.*;
import net.minecraft.block.material.MapColor;
import nl.melonstudios.create.block.BlockKineticBase;

import net.minecraft.block.Block;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import nl.melonstudios.create.kinetics.contraption.IWrenchable;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.utility.VoxelShape;

import javax.annotation.Nullable;
import java.util.*;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Electric block that is also a Create Legacy+ kinetic block (1.20 ElectricKineticBlock); same terminal / shape / metadata handling as ElectricBlock. Upstream's VoxelShape outlines become collision boxes + precise picking; block state
 * metadata is the index of the state in the block's valid state list (so at most 16 states, checked at startup).
 */
public abstract class ElectricKineticBlock extends BlockKineticBase implements IElectric, ITileEntityProvider {
    private BlockStateTerminalCollection terminals = null;
    private Map<IBlockState, VoxelShape> outlines = null;
    private Function<IBlockState, VoxelShape> outlineMapper = null;
    private List<IBlockState> metaStates;
    @Nullable
    protected Supplier<? extends TileEntity> tileFactory;

    public ElectricKineticBlock(Material material) {
        super(material, MapColor.IRON);
        setHardness(1.5f);
        setResistance(6f);
        setHarvestLevel("pickaxe", 0);
    }

    public ElectricKineticBlock tile(Supplier<? extends TileEntity> factory) {
        this.tileFactory = factory;
        return this;
    }

    // ------------------------------------------------------------------ states
    /** the properties of this block (1.20 createBlockStateDefinition) */
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {}

    @Override
    protected BlockStateContainer createBlockState() {
        List<IProperty<?>> props = new ArrayList<>();
        createBlockStateDefinition(props);
        return new BlockStateContainer(this, props.toArray(new IProperty[0]));
    }

    /** properties stored in metadata; others must come from getActualState */
    protected boolean isMetaProperty(IProperty<?> p) { return true; }

    private List<IBlockState> metaStates() {
        if (metaStates == null) {
            List<IBlockState> l = new ArrayList<>();
            for (IBlockState s : getBlockState().getValidStates()) {
                boolean base = true;
                for (IProperty<?> p : s.getPropertyKeys())
                    if (!isMetaProperty(p) && !s.getValue(p).equals(getDefaultState().getValue(p))) { base = false; break; }
                if (base) l.add(s);
            }
            if (l.size() > 16) throw new IllegalStateException(getRegistryName() + " has " + l.size() + " meta states (max 16)");
            metaStates = l;
        }
        return metaStates;
    }

    private IBlockState metaOnly(IBlockState s) {
        for (IProperty<?> p : s.getPropertyKeys())
            if (!isMetaProperty(p)) s = resetProp(s, p);
        return s;
    }

    private <T extends Comparable<T>> IBlockState resetProp(IBlockState s, IProperty<T> p) {
        return s.withProperty(p, getDefaultState().getValue(p));
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        int i = metaStates().indexOf(metaOnly(state));
        return Math.max(i, 0);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        List<IBlockState> l = metaStates();
        return meta >= 0 && meta < l.size() ? l.get(meta) : getDefaultState();
    }

    /** 1.20 getStateForPlacement(ctx); null = default state */
    @Nullable
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        return getDefaultState();
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer, EnumHand hand) {
        IBlockState s = getStateForPlacement(new PlaceContext(world, pos, facing, hitX, hitY, hitZ, placer));
        return s == null ? getDefaultState() : s;
    }

    // ------------------------------------------------------------------ terminals + shape
    protected void setTerminalCollection(BlockStateTerminalCollection terminals) {
        this.terminals = terminals;
        this.outlineMapper = terminals.shapeMapper();
        this.outlines = null;
    }

    protected void setShape(Function<IBlockState, VoxelShape> mapper) {
        this.outlineMapper = mapper;
        this.outlines = null;
    }

    @Nullable
    public VoxelShape getShape(IBlockState state) {
        if (outlineMapper == null) return null;
        if (outlines == null) outlines = new HashMap<>();
        return outlines.computeIfAbsent(state, outlineMapper);
    }

    @Override
    public ITerminalPlacement terminal(IBlockState state, int index) {
        if(terminals != null)
            return terminals.get(state, index);
        return null;
    }

    @Override
    public int terminalCount() {
        if(terminals != null)
            return terminals.count();
        return 0;
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        VoxelShape s = getShape(state.getActualState(source, pos));
        return s == null ? FULL_BLOCK_AABB : s.bounds();
    }

    @Override
    public void addCollisionBoxToList(IBlockState state, World world, BlockPos pos, AxisAlignedBB entityBox, List<AxisAlignedBB> out, @Nullable Entity entity, boolean actual) {
        VoxelShape s = getShape(state.getActualState(world, pos));
        if (s == null) { super.addCollisionBoxToList(state, world, pos, entityBox, out, entity, actual); return; }
        for (AxisAlignedBB b : s.boxes) addCollisionBoxToList(pos, entityBox, out, b);
    }

    @Nullable
    @Override
    public RayTraceResult collisionRayTrace(IBlockState state, World world, BlockPos pos, Vec3d start, Vec3d end) {
        VoxelShape s = getShape(state.getActualState(world, pos));
        if (s == null) return super.collisionRayTrace(state, world, pos, start, end);
        RayTraceResult best = null;
        double bestD = Double.MAX_VALUE;
        for (AxisAlignedBB b : s.boxes) {
            RayTraceResult r = rayTrace(pos, start, end, b);
            if (r != null) {
                double d = r.hitVec.squareDistanceTo(start);
                if (d < bestD) { bestD = d; best = r; }
            }
        }
        return best;
    }

    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public BlockRenderLayer getRenderLayer() { return BlockRenderLayer.CUTOUT; }

    // ------------------------------------------------------------------ tile
    @Nullable
    @Override
    public TileEntity createNewTileEntity(World worldIn, int meta) {
        return tileFactory == null ? null : tileFactory.get();
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return tileFactory != null;
    }

    @Override
    public boolean eventReceived(IBlockState state, World world, BlockPos pos, int id, int param) {
        TileEntity te = world.getTileEntity(pos);
        return te != null && te.receiveClientEvent(id, param);
    }

    // ------------------------------------------------------------------ wrench (Create Legacy+)
    /** wrench rotation; return the new state or null to do nothing (1.20 getRotatedBlockState) */
    @Nullable
    public IBlockState getRotatedBlockState(IBlockState originalState, EnumFacing targetedFace) {
        return null;
    }

    @Override
    public boolean onWrenched(World world, BlockPos pos, IBlockState state, EnumFacing side, float hitX, float hitY, float hitZ) {
        IBlockState n = getRotatedBlockState(state, side);
        if (n == null || n == state) return false;
        if (!world.isRemote) world.setBlockState(pos, n, 3);
        return true;
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        super.breakBlock(world, pos, state);
    }

    @Override
    public boolean onSneakWrenched(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        if (world.isRemote) return true;
        net.minecraft.util.NonNullList<ItemStack> drops = net.minecraft.util.NonNullList.create();
        getDrops(drops, world, pos, state, 0);
        world.setBlockState(pos, net.minecraft.init.Blocks.AIR.getDefaultState(), 3);
        if (!player.isCreative())
            for (ItemStack s : drops) if (!player.inventory.addItemStackToInventory(s)) player.dropItem(s, false);
        return true;
    }

    @Override
    public List<String> getGoggleInfo(World world, BlockPos pos, IBlockState state) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof org.patryk3211.powergrid.base.IHaveGoggleInformation g) {
            List<String> l = new ArrayList<>();
            g.addToGoggleTooltip(l, org.patryk3211.powergrid.PowerGrid.proxy.clientSneaking());
            List<String> k = super.getGoggleInfo(world, pos, state);
            if (!k.isEmpty()) { if (!l.isEmpty()) l.add(""); l.addAll(k); }
            return l;
        }
        return super.getGoggleInfo(world, pos, state);
    }

    public float resistance() {
        return BlockValues.resistance(this);
    }

    public float resistance(String suffix) {
        return BlockValues.resistance(this, suffix);
    }
}
