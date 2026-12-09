/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * CRT and its andesite / brass encased variants (upstream CRTBlock + EncasedCRTBlock) in one class.
 */
package org.patryk3211.powergrid.electricity.crt;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.collections.PGRegistry;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.info.ElectricTooltips;
import org.patryk3211.powergrid.electricity.info.IHaveElectricProperties;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Random;

public class CRTBlock extends HorizontalElectricBlock implements IHaveElectricProperties {
    /** 0 = bare CRT, else the Create Legacy+ casing metadata (0 andesite, 2 brass) + 1 */
    public enum Casing { NONE(-1), ANDESITE(0), BRASS(2);
        public final int casingMeta;
        Casing(int m) { casingMeta = m; }
    }

    static final ITextComponent HEATER = Lang.builder().translate("crt.heater").style(TextFormatting.RED).component();
    static final ITextComponent CATHODE = Lang.builder().translate("crt.cathode").style(TextFormatting.BLUE).component();
    static final ITextComponent GRID = Lang.builder().translate("crt.grid").style(TextFormatting.GRAY).component();
    static final ITextComponent ANODE = Lang.builder().translate("crt.anode").style(TextFormatting.RED).component();
    static final ITextComponent X_COIL = Lang.builder().translate("crt.coil.x").style(TextFormatting.RED).component();
    static final ITextComponent Y_COIL = Lang.builder().translate("crt.coil.y").style(TextFormatting.RED).component();
    static final ITextComponent COMMON_COIL = Lang.builder().translate("crt.coil.common").style(TextFormatting.BLUE).component();

    private static final VoxelShape SHAPE = VoxelShape.box(4, 2, 0, 12, 10, 12).or(
            VoxelShape.box(3, 1, 6, 13, 11, 9),
            VoxelShape.box(5, 3, 12, 11, 9, 15),
            VoxelShape.box(4, 0, 4, 12, 2, 12));

    public static final TerminalBoundingBox[] TERMINALS = new TerminalBoundingBox[] {
            new TerminalBoundingBox(CATHODE, 5, 5, 15, 6, 7, 16).withColor(IDecoratedTerminal.BLUE),
            new TerminalBoundingBox(HEATER, 10, 5, 15, 11, 7, 16).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(GRID, 7, 3, 15, 9, 4, 16),
            new TerminalBoundingBox(ANODE, 3, 6, 2, 4, 7, 3).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(X_COIL, 2, 2, 7, 3, 4, 8).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(Y_COIL, 13, 2, 7, 14, 4, 8).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(COMMON_COIL, 7, 11, 7, 9, 12, 8).withColor(IDecoratedTerminal.BLUE),
    };

    private static final VoxelShape ENCASED_SHAPE = VoxelShape.box(0, 0, 0, 16, 16, 14).or(
            VoxelShape.box(0, 0, 14, 16, 1, 16),
            VoxelShape.box(0, 1, 14, 3, 16, 16),
            VoxelShape.box(13, 1, 14, 16, 16, 16),
            VoxelShape.box(3, 11, 14, 13, 16, 16),
            VoxelShape.box(5, 3, 14, 11, 9, 15));

    public static final TerminalBoundingBox[] ENCASED_TERMINALS = new TerminalBoundingBox[] {
            new TerminalBoundingBox(CATHODE, 5, 5, 15, 6, 7, 16).withColor(IDecoratedTerminal.BLUE),
            new TerminalBoundingBox(HEATER, 10, 5, 15, 11, 7, 16).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(GRID, 7, 3, 15, 9, 4, 16),
            new TerminalBoundingBox(ANODE, 7, 7, 15, 9, 8, 16).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(X_COIL, 4, 2, 14, 5, 4, 15).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(Y_COIL, 11, 2, 14, 12, 4, 15).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(COMMON_COIL, 7, 9, 14, 9, 10, 15).withColor(IDecoratedTerminal.BLUE),
    };

    public final Casing casing;

    public CRTBlock(Casing casing) {
        super(casing == Casing.NONE ? Material.GLASS : Material.WOOD);
        this.casing = casing;
        setTerminalCollection(horizontalNorthTerminals(this, casing == Casing.NONE ? TERMINALS : ENCASED_TERMINALS, casing == Casing.NONE ? SHAPE : ENCASED_SHAPE));
        tile(CRTBlockEntity::new);
        if(casing == Casing.NONE) setSoundType(net.minecraft.block.SoundType.GLASS);
        else { setSoundType(net.minecraft.block.SoundType.WOOD); setHarvestLevel("axe", 0); }
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        var player = !ctx.isSneaking() ? ctx.getHorizontalDirection().getOpposite() : ctx.getHorizontalDirection();
        return getDefaultState().withProperty(HORIZONTAL_FACING, player);
    }

    private static boolean isCasing(ItemStack stack, Casing c) {
        Item i = stack.getItem();
        return i.getRegistryName() != null && i.getRegistryName().toString().equals("create:casing") && stack.getMetadata() == c.casingMeta;
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
        ItemStack stack = player.getHeldItem(hand);
        if(stack.getItem() == Items.DYE) {
            if(!world.isRemote && world.getTileEntity(pos) instanceof CRTBlockEntity be)
                be.setColor(EnumDyeColor.byDyeDamage(stack.getMetadata()));
            return true;
        }
        if(casing == Casing.NONE) {
            for(Casing c : new Casing[]{Casing.ANDESITE, Casing.BRASS}) {
                if(!isCasing(stack, c)) continue;
                if(!world.isRemote) {
                    Block encased = PGRegistry.block(c == Casing.ANDESITE ? "andesite_encased_crt" : "brass_encased_crt");
                    world.setBlockState(pos, encased.getDefaultState().withProperty(HORIZONTAL_FACING, state.getValue(HORIZONTAL_FACING)), 3);
                    if(!player.isCreative()) stack.shrink(1);
                }
                return true;
            }
        }
        return false;
    }

    /** sneak-wrench an encased CRT: back to the bare CRT, casing returned (upstream EncasedCRTBlock#onSneakWrenched) */
    @Override
    public boolean onSneakWrenched(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        if(casing == Casing.NONE)
            return super.onSneakWrenched(world, pos, state, player);
        if(world.isRemote) return true;
        world.setBlockState(pos, PGRegistry.block("crt").getDefaultState().withProperty(HORIZONTAL_FACING, state.getValue(HORIZONTAL_FACING)), 3);
        if(!player.isCreative()) {
            ItemStack c = casingStack();
            if(!c.isEmpty() && !player.inventory.addItemStackToInventory(c)) player.dropItem(c, false);
        }
        return true;
    }

    private ItemStack casingStack() {
        Item i = Item.getByNameOrId("create:casing");
        return i == null ? ItemStack.EMPTY : new ItemStack(i, 1, casing.casingMeta);
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        drops.add(new ItemStack(PGRegistry.item("crt")));
        if(casing != Casing.NONE) {
            ItemStack c = casingStack();
            if(!c.isEmpty()) drops.add(c);
        }
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return PGRegistry.item("crt");
    }

    @Override
    public ItemStack getPickBlock(IBlockState state, net.minecraft.util.math.RayTraceResult target, World world, BlockPos pos, EntityPlayer player) {
        return new ItemStack(PGRegistry.item("crt"));
    }

    @Override
    public void appendProperties(ItemStack stack, @Nullable EntityPlayer player, List<String> tooltip) {
        ElectricTooltips.voltage("tooltip.crt.deflection", TextFormatting.DARK_AQUA, 20, tooltip);
        ElectricTooltips.voltage("tooltip.crt.heater", TextFormatting.YELLOW, 12, tooltip);
        ElectricTooltips.voltage("tooltip.crt.anode", TextFormatting.RED, 1000, tooltip);
        ElectricTooltips.voltage("tooltip.crt.grid", TextFormatting.DARK_AQUA, -10, tooltip);
    }
}
