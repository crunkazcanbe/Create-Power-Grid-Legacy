/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.equipment.portablebattery;

import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.electricity.wire.WireItem;
import org.patryk3211.powergrid.electricity.wire.powercord.IAcceptCord;
import org.patryk3211.powergrid.utility.VoxelShape;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/** The Portable Battery set down: wire its two terminals to a supply to charge it; empty-hand click to wear it. */
public class PortableBatteryBlock extends HorizontalElectricBlock implements IAcceptCord {
    private static final VoxelShape SHAPE = VoxelShape.box(4, 0, 4, 12, 9, 12).or(VoxelShape.box(5, 9, 5, 11, 12, 11));
    private static final TerminalBoundingBox[] TERMINALS_NORTH = new TerminalBoundingBox[] {
        new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 4.5, 9.5, 6.5, 6.5, 12.5, 9.5),
        new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 9.5, 9.5, 6.5, 11.5, 12.5, 9.5)
    };

    private final Supplier<Item> item;

    public PortableBatteryBlock(Supplier<Item> item) {
        super(Material.IRON);
        this.item = item;
        setSoundType(SoundType.METAL);
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStates(state -> BlockStateTerminalCollection
                        .each(TERMINALS_NORTH, terminal -> terminal
                                .rotateAroundY((int) (180 - state.getValue(HORIZONTAL_FACING).getHorizontalAngle()))))
                .withShapeMapper(state -> SHAPE)
                .build());
        tile(PortableBatteryBlockEntity::new);
    }

    public int capacity() {
        return ModdedConfigs.server().equipment.portableBatteryBaseCapacity.get();
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        if(player.isSneaking() || hand != EnumHand.MAIN_HAND)
            return false;
        var held = player.getHeldItemMainhand().getItem();
        if(held instanceof ItemBlock || held instanceof WireItem)
            return false;
        if(!player.getItemStackFromSlot(EntityEquipmentSlot.CHEST).isEmpty())
            return false;
        if(!world.isRemote) {
            world.playSound(null, pos, SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.PLAYERS, .75f, 1);
            player.setItemStackToSlot(EntityEquipmentSlot.CHEST, stackOf(world, pos));
            world.setBlockToAir(pos);
        }
        return true;
    }

    ItemStack stackOf(IBlockAccess world, BlockPos pos) {
        ItemStack stack = new ItemStack(item.get(), 1);
        TileEntity te = world.getTileEntity(pos);
        NBTTagCompound tag = te instanceof PortableBatteryBlockEntity be ? be.getVanillaTag() : new NBTTagCompound();
        tag.setInteger("Charge", te instanceof PortableBatteryBlockEntity be ? be.getCharge() : 0);
        stack.setTagCompound(tag);
        return stack;
    }

    @Override
    public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack) {
        super.onBlockPlacedBy(world, pos, state, placer, stack);
        if(world.isRemote)
            return;
        TileEntity te = world.getTileEntity(pos);
        if(te instanceof PortableBatteryBlockEntity be) {
            be.setCharge(BatteryUtils.getCurrentCharge(stack));
            be.setTags(stack.hasTagCompound() ? stack.getTagCompound().copy() : new NBTTagCompound());
            be.markDirty();
        }
    }

    @Override
    public boolean removedByPlayer(IBlockState state, World world, BlockPos pos, EntityPlayer player, boolean willHarvest) {
        return willHarvest || super.removedByPlayer(state, world, pos, player, false);
    }

    @Override
    public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state, @Nullable TileEntity te, ItemStack tool) {
        super.harvestBlock(world, player, pos, state, te, tool);
        world.setBlockToAir(pos);
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        drops.add(stackOf(world, pos));
    }

    @Override
    public ItemStack getPickBlock(IBlockState state, RayTraceResult target, World world, BlockPos pos, EntityPlayer player) {
        return stackOf(world, pos);
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state) {
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        TileEntity te = world.getTileEntity(pos);
        return te instanceof PortableBatteryBlockEntity be ? be.getComparatorOutput() : 0;
    }
}
