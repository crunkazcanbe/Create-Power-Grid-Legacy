/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.general.ceilingtile.lamp;

import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.patryk3211.powergrid.collections.PGRegistry;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.electricity.light.bulb.LightBulb;
import org.patryk3211.powergrid.general.ceilingtile.CeilingBlock;
import org.patryk3211.powergrid.utility.VoxelShape;

import java.util.List;
import java.util.Locale;

/** Ceiling tile with a factory light built in. TODO(merge): IAcceptCord once the cord package is merged. */
public class CeilingTileLampBlock extends ElectricBlock implements CeilingBlock.ICeiling, org.patryk3211.powergrid.electricity.wire.powercord.IAcceptCord {
    public enum State implements IStringSerializable {
        EMPTY, LAMP, LAMP_LOW_POWER, LAMP_ON;
        @Override public String getName() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final PropertyEnum<State> STATE = PropertyEnum.create("state", State.class);

    private static final VoxelShape SHAPE = VoxelShape.box(0, 0, 0, 16, 2, 16).or(VoxelShape.box(1, 2, 1, 15, 3, 15), VoxelShape.box(2, 3, 2, 14, 9, 14));

    private static final TerminalBoundingBox[] TERMINALS = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 3, 9, 3, 6, 11, 6),
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 10, 9, 10, 13, 11, 13)
    };

    public CeilingTileLampBlock() {
        super(Material.ROCK);
        setDefaultState(getDefaultState().withProperty(STATE, State.EMPTY));
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStates(state -> TERMINALS)
                .withShapeMapper(state -> SHAPE)
                .build());
        tile(CeilingTileLampBlockEntity::new);
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(STATE);
    }

    @Override
    public int getLightValue(IBlockState state, IBlockAccess world, BlockPos pos) {
        return switch(state.getValue(STATE)) {
            case LAMP_LOW_POWER -> LightBulb.LIGHT_LEVEL_LOW_POWER;
            case LAMP_ON -> LightBulb.LIGHT_LEVEL_FULL_POWER;
            default -> 0;
        };
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float hx, float hy, float hz) {
        if(CeilingBlock.placementHelper(world, pos, player, hand, side, hx, hz))
            return true;
        if(hand != EnumHand.MAIN_HAND)
            return false;
        var stack = player.getHeldItemMainhand();
        if(!(world.getTileEntity(pos) instanceof CeilingTileLampBlockEntity be))
            return false;
        if(stack.isEmpty() || stack.getItem() instanceof LightBulb) {
            if(stack.isEmpty() && be.getBulbState() == null)
                return false;
            be.replaceBulb(player, hand, stack);
            return true;
        }
        return false;
    }

    @Override
    public boolean onWrenched(World world, BlockPos pos, IBlockState state, EnumFacing side, float hitX, float hitY, float hitZ) {
        if(world.getTileEntity(pos) instanceof CeilingTileLampBlockEntity be && be.getBulbState() != null && !be.getBulbState().isBurned() && !world.isRemote)
            spawnAsEntity(world, pos, be.getBulbState().toStack());
        return CeilingBlock.removeCeilingAttachment(world, pos, null, "factory_light");
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        Item tile = PGRegistry.item("ceiling_tile"), light = PGRegistry.item("factory_light");
        if(tile != null) drops.add(new ItemStack(tile));
        if(light != null) drops.add(new ItemStack(light));
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        if(world.getTileEntity(pos) instanceof CeilingTileLampBlockEntity be && !world.isRemote && be.getBulbState() != null && !be.getBulbState().isBurned())
            spawnAsEntity(world, pos, be.getBulbState().toStack());
        super.breakBlock(world, pos, state);
    }

    @Override
    public ItemStack getPickBlock(IBlockState state, RayTraceResult target, World world, BlockPos pos, EntityPlayer player) {
        Item light = PGRegistry.item("factory_light");
        return light == null ? ItemStack.EMPTY : new ItemStack(light);
    }
}
