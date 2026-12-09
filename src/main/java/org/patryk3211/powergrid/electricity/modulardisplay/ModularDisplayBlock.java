/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.modulardisplay;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.patryk3211.powergrid.collections.PGRegistry;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.utility.VoxelShape;

public class ModularDisplayBlock extends HorizontalElectricBlock {
    private static final VoxelShape NORTH_SHAPE = VoxelShape.box(0, 0, 0, 16, 16, 10);

    private static final TerminalBoundingBox[] NORTH_TERMINALS = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 3, 12, 10, 5, 13, 11).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.RESET, 3, 10, 10, 5, 11, 11),
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 11, 12, 10, 13, 13, 11).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.RESET, 11, 10, 10, 13, 11, 11),
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 3, 5, 10, 5, 6, 11).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.RESET, 3, 3, 10, 5, 4, 11),
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 11, 5, 10, 13, 6, 11).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.RESET, 11, 3, 10, 13, 4, 11),
            new TerminalBoundingBox(IDecoratedTerminal.CASE_COMMON, 7, 7, 10, 9, 9, 11).withColor(IDecoratedTerminal.BLUE),
    };

    public ModularDisplayBlock() {
        super(Material.ROCK);
        setTerminalCollection(horizontalNorthTerminals(this, NORTH_TERMINALS, NORTH_SHAPE));
        tile(ModularDisplayBlockEntity::new);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
        EnumFacing facing = state.getValue(HORIZONTAL_FACING);
        if(side != facing || hand != EnumHand.MAIN_HAND) return false;
        int slot = ModularDisplayBlockEntity.slotAt(facing, hitX, hitY, hitZ);
        if(slot < 0) return false;
        if(world.isRemote) return true;
        TileEntity be = world.getTileEntity(pos);
        if(!(be instanceof ModularDisplayBlockEntity display)) return true;
        ItemStack held = player.getHeldItemMainhand();
        if(held.getItem() == Items.DYE) {
            display.setColor(slot, EnumDyeColor.byDyeDamage(held.getMetadata()));
            return true;
        }
        display.interact(slot, player);
        return true;
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        if(!world.isRemote && world.getTileEntity(pos) instanceof ModularDisplayBlockEntity display) {
            int count = 0;
            for(int i = 0; i < ModularDisplayBlockEntity.SLOT_COUNT; i++) if(display.getModule(i) != null) count++;
            if(count > 0) spawnAsEntity(world, pos, new ItemStack(PGRegistry.item("display_module"), count));
        }
        super.breakBlock(world, pos, state);
    }
}
