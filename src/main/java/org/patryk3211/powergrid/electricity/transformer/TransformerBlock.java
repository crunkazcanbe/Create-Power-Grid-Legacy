/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.transformer;

import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.patryk3211.powergrid.collections.PGRegistry;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.IWireUseHandler;
import org.patryk3211.powergrid.electricity.wire.WireCutterItem;
import org.patryk3211.powergrid.electricity.wire.WireItem;
import org.patryk3211.powergrid.utility.Lang;

import javax.annotation.Nullable;
import java.util.Random;

/**
 * Transformer (wound on transformer cores): click a terminal with copper wire, then the transformer body to choose the
 * number of turns, then the second terminal of the coil. First coil = primary, second = secondary. Wire cutter takes the
 * last coil off. Breaking drops the core and the coil wire.
 */
public abstract class TransformerBlock extends ElectricBlock implements IWireUseHandler {
    public static final PropertyInteger COILS = PropertyInteger.create("coils", 0, 2);
    private final int maxTurns;

    public TransformerBlock(int maxTurns) {
        super(Material.IRON);
        setHardness(3.0f);
        this.maxTurns = maxTurns;
    }

    @Nullable
    public abstract TransformerBlockEntity getBlockEntity(World world, BlockPos pos, IBlockState state);

    protected abstract boolean isInitiator(BlockPos pos, IBlockState state, BlockPos initiator);

    @Nullable
    @Override
    public ElectricBehaviour getBehaviour(World world, BlockPos pos, IBlockState state) {
        var be = getBlockEntity(world, pos, state);
        return be == null ? null : be.getElectricBehaviour();
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return PGRegistry.item("transformer_core");
    }

    @Override
    public ItemStack getPickBlock(IBlockState state, RayTraceResult target, World world, BlockPos pos, EntityPlayer player) {
        return new ItemStack(PGRegistry.item("transformer_core"));
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        // coil wire comes back (upstream getDrops with the block entity)
        TileEntity te = world.getTileEntity(pos);
        if(!world.isRemote && te instanceof TransformerBlockEntity tbe && tbe.isHolder()) {
            int turns = 0;
            if(tbe.getSecondary() != null && tbe.getSecondary().isDefined()) turns += tbe.getSecondary().getTurns();
            if(tbe.getPrimary() != null && tbe.getPrimary().isDefined()) turns += tbe.getPrimary().getTurns();
            var wire = PGRegistry.item("wire");
            for(; turns > 0; turns -= 64)
                spawnAsEntity(world, pos, new ItemStack(wire, Math.min(turns, 64)));
        }
        super.breakBlock(world, pos, state);
    }

    @Override
    public EnumActionResult onWire(IBlockState state, World world, BlockPos pos, EntityPlayer player, EnumHand hand, Vec3d hit) {
        var stack = player.getHeldItem(hand);
        var nbt = stack.getTagCompound();
        // Check if wire is in winding mode.
        if(nbt != null && nbt.hasKey("Turns")) {
            var posArray = nbt.getIntArray("Initiator");
            var initiatorPosition = new BlockPos(posArray[0], posArray[1], posArray[2]);
            if(isInitiator(pos, state, initiatorPosition))
                return onWinding(state, world, pos, player, hand, hit);
            return EnumActionResult.FAIL;
        }
        // Not in winding mode, regular wire terminal check.
        if(terminalIndexAt(state, hit) >= 0)
            return EnumActionResult.PASS;
        // Not hit a terminal.
        if(nbt != null && nbt.hasKey("Connection")) {
            if(!(stack.getItem() instanceof WireItem w) || !w.type.id.equals("wire")) {
                // Only copper wire can be used to wind transformers
                return EnumActionResult.FAIL;
            }
            var be = getBlockEntity(world, pos, state);
            if(be == null)
                return EnumActionResult.FAIL;
            var endpoint = IWireEndpoint.deserialize(nbt.getCompoundTag("Connection"));
            if(!(endpoint instanceof BlockWireEndpoint blockEndpoint))
                return EnumActionResult.FAIL;
            if(be.isTerminalUsed(blockEndpoint.getTerminal())) {
                message(player, Lang.translate("message.coil_exists").style(TextFormatting.RED));
                return EnumActionResult.FAIL;
            }
            if(isInitiator(pos, state, blockEndpoint.getPos())) {
                // Put into winding mode.
                if(world.isRemote) {
                    var cap = be.hasPrimary() ? be.getPrimary().getTurns() : 0;
                    TransformerWindingClient.open(this, hand, 1, cap);
                }
                return EnumActionResult.SUCCESS;
            }
            return EnumActionResult.PASS;
        }
        return EnumActionResult.PASS;
    }

    public EnumActionResult onWinding(IBlockState state, World world, BlockPos pos, EntityPlayer player, EnumHand hand, Vec3d hit) {
        var terminal = terminalIndexAt(state, hit);
        var stack = player.getHeldItem(hand);
        var nbt = stack.getTagCompound();
        var turns = nbt.getInteger("Turns");
        var be = getBlockEntity(world, pos, state);
        if(be == null)
            return EnumActionResult.FAIL;
        if(terminal >= 0) {
            // Make coil between selected terminals.
            var firstTerminal = nbt.getInteger("Terminal");
            if(terminal == firstTerminal) {
                message(player, Lang.translate("message.coil_same_terminal").style(TextFormatting.RED));
                return EnumActionResult.FAIL;
            }
            if(!player.isCreative() && count(player, stack.getItem()) < turns) {
                message(player, Lang.translate("message.coil_missing_items").style(TextFormatting.RED));
                return EnumActionResult.FAIL;
            }
            int have = be.hasPrimary() ? be.getPrimary().getTurns() : 0;
            if(turns + have > maxTurns) {
                message(player, Lang.translate("message.coil_max_turns").style(TextFormatting.RED));
                return EnumActionResult.FAIL;
            }
            if(!world.isRemote) {
                if(be.hasPrimary()) {
                    be.makeSecondary(firstTerminal, terminal, turns, stack.getItem());
                } else {
                    be.makePrimary(firstTerminal, terminal, turns, stack.getItem());
                }
                if(!player.isCreative())
                    remove(player, stack.getItem(), turns);
                stack.setTagCompound(null);
            }
            return EnumActionResult.SUCCESS;
        } else {
            if(world.isRemote) {
                var cap = be.hasPrimary() ? be.getPrimary().getTurns() : 0;
                TransformerWindingClient.open(this, hand, turns, cap);
            }
            return EnumActionResult.SUCCESS;
        }
    }

    private static int count(EntityPlayer p, Item item) {
        int n = 0;
        for(ItemStack s : p.inventory.mainInventory) if(s.getItem() == item) n += s.getCount();
        for(ItemStack s : p.inventory.offHandInventory) if(s.getItem() == item) n += s.getCount();
        return n;
    }

    private static void remove(EntityPlayer p, Item item, int count) {
        for(NonNullList<ItemStack> inv : java.util.Arrays.asList(p.inventory.mainInventory, p.inventory.offHandInventory))
            for(ItemStack s : inv) {
                if(count <= 0) return;
                if(s.getItem() != item) continue;
                int take = Math.min(count, s.getCount());
                s.shrink(take);
                count -= take;
            }
    }

    static void message(EntityPlayer player, Lang.Builder b) {
        player.sendStatusMessage(b.component(), true);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        var stack = player.getHeldItem(hand);
        if(!(stack.getItem() instanceof WireCutterItem))
            return false;
        if(world.isRemote)
            return true;
        var be = getBlockEntity(world, pos, state);
        if(be == null)
            return false;
        TransformerCoilParameters coil = be.hasSecondary() ? be.getSecondary() : be.hasPrimary() ? be.getPrimary() : null;
        if(coil == null)
            return false;
        if(!player.isCreative()) {
            var item = coil.getItem();
            for(int items = coil.getTurns(); items > 0; items -= 64)
                if(!player.inventory.addItemStackToInventory(new ItemStack(item, Math.min(64, items))))
                    player.dropItem(new ItemStack(item, Math.min(64, items)), false);
        }
        if(be.hasSecondary()) be.removeSecondary(); else be.removePrimary();
        return true;
    }

    public int getMaxTurns() {
        return maxTurns;
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        return state;
    }
}
