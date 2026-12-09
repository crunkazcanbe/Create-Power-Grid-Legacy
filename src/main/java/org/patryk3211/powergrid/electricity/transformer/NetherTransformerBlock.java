/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.transformer;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.CustomProperties;
import org.patryk3211.powergrid.collections.PGRegistry;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.electricity.deviceconnector.IAcceptConnector;
import org.patryk3211.powergrid.utility.VoxelShape;
import org.patryk3211.powergrid.utility.VoxelShaper;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Random;

/** Nether transformer: two blocks in front of a nether portal; its twin on the other side of the portal shares the power. */
public class NetherTransformerBlock extends ElectricBlock implements IAcceptConnector {
    public static final PropertyEnum<EnumFacing.Axis> HORIZONTAL_AXIS = CustomProperties.HORIZONTAL_AXIS;
    public static final PropertyInteger PART = PropertyInteger.create("part", 0, 3);

    public static final TerminalBoundingBox[] TERMINALS = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 1, 14, 6, 5, 16, 10),
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 11, 14, 6, 15, 16, 10)
    };

    public static final VoxelShape SHAPE_BOTTOM = VoxelShape.box(2, 0, 0, 14, 16, 16);
    public static final VoxelShape SHAPE_TOP = VoxelShape.box(2, 0, 0, 14, 12, 16)
            .or(VoxelShape.box(1, 10, 6, 5, 14, 10), VoxelShape.box(11, 10, 6, 15, 14, 10));

    public NetherTransformerBlock() {
        super(Material.IRON);
        setHardness(3.0f);
        setLightLevel(9 / 15f);
        var shaperBot = VoxelShaper.forHorizontalAxis(SHAPE_BOTTOM, EnumFacing.Axis.Z);
        var shaperTop = VoxelShaper.forHorizontalAxis(SHAPE_TOP, EnumFacing.Axis.Z);
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStates(state -> {
                    if(state.getValue(PART) >= 2) {
                        return BlockStateTerminalCollection.each(TERMINALS, terminal -> switch(state.getValue(HORIZONTAL_AXIS)) {
                            case Z -> terminal;
                            case X -> terminal.rotateAroundY(90);
                            default -> throw new IllegalStateException();
                        });
                    } else {
                        return new TerminalBoundingBox[2];
                    }
                })
                .withShapeMapper(state -> state.getValue(PART) >= 2 ? shaperTop.get(state.getValue(HORIZONTAL_AXIS)) : shaperBot.get(state.getValue(HORIZONTAL_AXIS)))
                .build());
        tile(NetherTransformerBlockEntity::new);
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HORIZONTAL_AXIS);
        builder.add(PART);
    }

    /** the electric tile is the top part (it has the terminals) */
    @Override
    public boolean hasTileEntity(IBlockState state) {
        return state.getValue(PART) >= 2;
    }

    @Nullable
    @Override
    public TileEntity createNewTileEntity(World worldIn, int meta) {
        return getStateFromMeta(meta).getValue(PART) >= 2 ? new NetherTransformerBlockEntity() : null;
    }

    @Nullable
    @Override
    public ElectricBehaviour getBehaviour(World world, BlockPos pos, IBlockState state) {
        return BlockEntityBehaviour.get(world, state.getValue(PART) >= 2 ? pos : pos.up(), ElectricBehaviour.TYPE);
    }

    static int portalOffset(IBlockState state) {
        return switch(state.getValue(PART)) {
            case 0, 2 -> 1;
            default -> -1;
        };
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        super.neighborChanged(state, world, pos, blockIn, fromPos);
        if(world.isRemote)
            return;
        var axis = state.getValue(HORIZONTAL_AXIS);
        var portal = pos.offset(EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, axis), portalOffset(state));
        var partner = state.getValue(PART) >= 2 ? pos.down() : pos.up();
        if(world.getBlockState(portal).getBlock() != Blocks.PORTAL || world.getBlockState(partner).getBlock() != this)
            world.setBlockToAir(pos);
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        TileEntity te = world.getTileEntity(state.getValue(PART) >= 2 ? pos : pos.up());
        if(!world.isRemote && te instanceof NetherTransformerBlockEntity nte)
            nte.destroyOtherSide();
        super.breakBlock(world, pos, state);
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return PGRegistry.item("transformer_core");
    }

    @Override
    public ItemStack getPickBlock(IBlockState state, RayTraceResult target, World world, BlockPos pos, EntityPlayer player) {
        return new ItemStack(PGRegistry.item("transformer_core"));
    }

    @SideOnly(Side.CLIENT)
    @Override
    public void randomDisplayTick(IBlockState state, World level, BlockPos pos, Random random) {
        if(state.getValue(PART) >= 2)
            return;
        var axis = state.getValue(HORIZONTAL_AXIS);
        var portalDir = EnumFacing.getFacingFromAxis(state.getValue(PART) == 1 ? EnumFacing.AxisDirection.NEGATIVE : EnumFacing.AxisDirection.POSITIVE, axis);
        double x = pos.getX() - 0.125 + portalDir.getXOffset(), z = pos.getZ() - 0.125 + portalDir.getZOffset();
        level.spawnParticle(EnumParticleTypes.PORTAL, x + random.nextFloat() * 1.25, pos.getY() + 0.5, z + random.nextFloat() * 1.25, 0, 0.04, 0);
    }

    @Override
    public boolean onWrenched(World world, BlockPos pos, IBlockState state, EnumFacing side, float hitX, float hitY, float hitZ) {
        return false;
    }
}
