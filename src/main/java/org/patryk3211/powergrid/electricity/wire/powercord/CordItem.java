/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.wire.powercord;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.WireConnection;
import org.patryk3211.powergrid.electricity.wire.WireItem;
import org.patryk3211.powergrid.electricity.wire.WireType;
import org.patryk3211.powergrid.utility.Lang;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Power cord: a two-conductor cable plugged into devices (upstream CordItem + CordEntity). Right-click a device, then a
 * second one: the 1.12 port lays two hanging "cord" wires, terminal 0 to 0 and 1 to 1, with upstream's length / item /
 * resistance rules. Cutting one conductor removes the pair ({@link #tickPairs}).
 */
public class CordItem extends WireItem {
    public CordItem() {
        this(WireType.get("cord"));
    }

    protected CordItem(WireType type) {
        super(type);
    }

    /** extra data stored on the conductor wires (string light colour pattern) */
    @Nullable
    protected int[] pattern(ItemStack stack) {
        return null;
    }

    /** the cord terminals (0, 1) of the block at pos, or null if a cord cannot plug in there */
    @Nullable
    public static ElectricBehaviour cordTarget(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        if(!(state.getBlock() instanceof IElectric electric))
            return null;
        ElectricBehaviour b = BlockEntityBehaviour.get(world, pos, ElectricBehaviour.TYPE);
        if(b == null || !b.hasTerminal(0) || !b.hasTerminal(1))
            return null;
        if(state.getBlock() instanceof IAcceptCord || electric.terminalCount() == 0)
            return b;
        return null;
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        ItemStack stack = player.getHeldItem(hand);
        if(cordTarget(world, pos) == null)
            return EnumActionResult.PASS;
        if(world.isRemote)
            return EnumActionResult.SUCCESS;
        NBTTagCompound tag = stack.getTagCompound();
        if(tag != null && tag.hasKey("CordFrom")) {
            BlockPos first = BlockPos.fromLong(tag.getLong("CordFrom"));
            var result = connectCord(world, player, stack, hand, first, pos);
            if(result == EnumActionResult.SUCCESS) {
                tag.removeTag("CordFrom");
                if(tag.isEmpty()) stack.setTagCompound(null);
            }
            return result;
        }
        if(tag == null) { tag = new NBTTagCompound(); stack.setTagCompound(tag); }
        tag.setLong("CordFrom", pos.toLong());
        player.sendStatusMessage(Lang.translate("message.connection_next").style(TextFormatting.GRAY).component(), true);
        return EnumActionResult.SUCCESS;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if(player.isSneaking() && stack.hasTagCompound() && stack.getTagCompound().hasKey("CordFrom")) {
            if(!world.isRemote) {
                stack.getTagCompound().removeTag("CordFrom");
                if(stack.getTagCompound().isEmpty()) stack.setTagCompound(null);
                player.sendStatusMessage(Lang.translate("message.connection_reset").style(TextFormatting.GRAY).component(), true);
            }
            return new ActionResult<>(EnumActionResult.SUCCESS, stack);
        }
        return new ActionResult<>(EnumActionResult.PASS, stack);
    }

    @Override
    public boolean hasEffect(ItemStack stack) {
        return stack.hasTagCompound() && stack.getTagCompound().hasKey("CordFrom");
    }

    private EnumActionResult connectCord(World world, EntityPlayer player, ItemStack stack, EnumHand hand, BlockPos a, BlockPos b) {
        var nets = GlobalElectricNetworks.getWorldNetworks(world);
        if(a.equals(b) || cordTarget(world, a) == null || cordTarget(world, b) == null) {
            player.sendStatusMessage(Lang.translate("message.connection_failed").style(TextFormatting.RED).component(), true);
            return EnumActionResult.FAIL;
        }
        var a0 = new BlockWireEndpoint(a, 0); var a1 = new BlockWireEndpoint(a, 1);
        var b0 = new BlockWireEndpoint(b, 0); var b1 = new BlockWireEndpoint(b, 1);
        if(nets.hasConnection(a0, b0) || nets.hasConnection(a1, b1)) {
            player.sendStatusMessage(Lang.translate("message.connection_exists").style(TextFormatting.RED).component(), true);
            return EnumActionResult.FAIL;
        }
        Vec3d pa = new Vec3d(a.getX() + .5, a.getY() + .5, a.getZ() + .5), pb = new Vec3d(b.getX() + .5, b.getY() + .5, b.getZ() + .5);
        float distance = (float) pa.distanceTo(pb);
        if(distance > type.maximumLength) {
            player.sendStatusMessage(Lang.translate("message.connection_too_long").style(TextFormatting.RED).component(), true);
            return EnumActionResult.FAIL;
        }
        int required = Math.max(Math.round(distance * type.itemsPerMeter), 1);
        if(!player.isCreative() && count(player) < required) {
            player.sendStatusMessage(Lang.translate("message.connection_missing_items").style(TextFormatting.RED).component(), true);
            return EnumActionResult.FAIL;
        }
        int color = -1;
        ItemStack off = player.getHeldItem(hand == EnumHand.MAIN_HAND ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND);
        if(type.colorable && off.getItem() == Items.DYE)
            color = EnumDyeColor.byDyeDamage(off.getMetadata()).getColorValue();
        nets.addWire(a0, b0, type, required, color, pattern(stack));
        nets.addWire(a1, b1, type, required, color);
        if(!player.isCreative())
            take(player, required);
        world.playSound(null, pb.x, pb.y, pb.z, SoundEvents.BLOCK_CLOTH_PLACE, SoundCategory.BLOCKS, 0.6f, 1.2f);
        return EnumActionResult.SUCCESS;
    }

    private int count(EntityPlayer player) {
        int n = 0;
        for(ItemStack s : player.inventory.mainInventory) if(s.getItem() == this) n += s.getCount();
        for(ItemStack s : player.inventory.offHandInventory) if(s.getItem() == this) n += s.getCount();
        return n;
    }

    private void take(EntityPlayer player, int count) {
        for(List<ItemStack> inv : java.util.Arrays.asList(player.inventory.mainInventory, player.inventory.offHandInventory))
            for(ItemStack s : inv) {
                if(count <= 0) return;
                if(s.getItem() != this) continue;
                int t = Math.min(count, s.getCount());
                s.shrink(t);
                count -= t;
            }
    }

    private static boolean samePositions(WireConnection x, WireConnection y) {
        var xa = x.endpoint1.getPos(); var xb = x.endpoint2.getPos();
        var ya = y.endpoint1.getPos(); var yb = y.endpoint2.getPos();
        return xa.equals(ya) && xb.equals(yb) || xa.equals(yb) && xb.equals(ya);
    }

    /** before a block with cords is broken: drop each cord pair to one conductor, so its items drop only once */
    public static void beforeBreak(World world, BlockPos pos) {
        var nets = GlobalElectricNetworks.getIfPresent(world);
        if(nets == null || world.isRemote)
            return;
        List<WireConnection> cords = new ArrayList<>();
        for(int t = 0; t < 2; t++)
            for(var w : nets.wiresAt(new BlockWireEndpoint(pos, t))) if(w.type.cord) cords.add(w);
        List<WireConnection> removed = new ArrayList<>();
        for(var w : cords) {
            if(removed.contains(w)) continue;
            for(var o : cords) {
                if(o != w && !removed.contains(o) && samePositions(o, w)) { removed.add(o); break; }
            }
        }
        for(var w : removed) nets.removeWire(w, false);
    }

    /** server, every 10 ticks: a cord conductor whose partner was cut / burned goes too (its items were already dropped once) */
    public static void tickPairs(World world) {
        if(world.isRemote || world.getTotalWorldTime() % 10 != 0)
            return;
        var nets = GlobalElectricNetworks.getIfPresent(world);
        if(nets == null)
            return;
        List<WireConnection> cords = new ArrayList<>();
        for(var w : nets.wires.values()) if(w.type.cord) cords.add(w);
        for(var w : cords) {
            boolean paired = false;
            for(var o : cords) {
                if(o != w && o.type == w.type && samePositions(o, w)) { paired = true; break; }
            }
            if(!paired && nets.wires.containsKey(w.id))
                nets.removeWire(w, false);
        }
    }
}
