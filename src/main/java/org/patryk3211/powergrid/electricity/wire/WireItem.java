/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.wire;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.*;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.WorldNetworks;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.NumberFormats;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A wire item: right-click a terminal, then another one, to hang a wire between them (upstream WireItem +
 * IElectric#onWire + makeHangingWireConnection rules: max length per material, items used = round(length x items/m),
 * dye in the off hand colours insulated wire). Sneak + right-click in the air forgets the first terminal.
 */
public class WireItem extends Item {
    private static final Map<WireType, Item> BY_TYPE = new HashMap<>();
    public final WireType type;

    public WireItem(WireType type) {
        this.type = type;
        BY_TYPE.put(type, this);
    }

    @Nullable
    public static Item itemFor(WireType type) { return BY_TYPE.get(type); }

    public static boolean isLightWire(ItemStack stack) {
        return stack.getItem() instanceof WireItem w && w.type.light;
    }

    public static boolean isHeavyWire(ItemStack stack) {
        return stack.getItem() instanceof WireItem w && !w.type.light;
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        ItemStack stack = player.getHeldItem(hand);
        IBlockState state = world.getBlockState(pos).getActualState(world, pos);
        if(!(state.getBlock() instanceof IElectric electric))
            return EnumActionResult.PASS;
        if(state.getBlock() instanceof IWireUseHandler handler) {
            // devices with their own wire interaction (transformer winding)
            EnumActionResult r = handler.onWire(state, world, pos, player, hand, new Vec3d(hitX, hitY, hitZ));
            if(r != EnumActionResult.PASS)
                return r;
        }
        int terminal = electric.terminalIndexAt(state, new Vec3d(hitX, hitY, hitZ));
        if(terminal < 0)
            terminal = nearestTerminal(electric, state, new Vec3d(hitX, hitY, hitZ));
        if(terminal < 0)
            return EnumActionResult.PASS;
        if(!electric.accepts(stack)) {
            message(player, Lang.translate("message.connection_incorrect_wire_type").style(TextFormatting.RED));
            return EnumActionResult.FAIL;
        }
        var endpoint = new BlockWireEndpoint(pos, terminal);
        NBTTagCompound tag = stack.getTagCompound();
        if(tag != null && tag.hasKey("Connection")) {
            var first = IWireEndpoint.deserialize(tag.getCompoundTag("Connection"));
            if(!(first instanceof BlockWireEndpoint firstBlock))
                return EnumActionResult.FAIL;
            if(world.isRemote)
                return EnumActionResult.SUCCESS;
            var result = connect(world, player, stack, hand, firstBlock, endpoint);
            if(result == EnumActionResult.SUCCESS) {
                tag.removeTag("Connection");
                if(tag.isEmpty()) stack.setTagCompound(null);
            }
            return result;
        } else {
            if(world.isRemote)
                return EnumActionResult.SUCCESS;
            if(tag == null) { tag = new NBTTagCompound(); stack.setTagCompound(tag); }
            tag.setTag("Connection", endpoint.serialize());
            message(player, Lang.translate("message.connection_next").style(TextFormatting.GRAY));
            return EnumActionResult.SUCCESS;
        }
    }

    /** 1.12 picking is per block; when the hit is not exactly on a terminal box use the closest terminal within 4 px */
    private static int nearestTerminal(IElectric electric, IBlockState state, Vec3d hit) {
        int best = -1;
        double bestD = 0.25 * 0.25;
        for(int i = 0; i < electric.terminalCount(); i++) {
            var t = electric.terminal(state, i);
            if(t == null) continue;
            double d = t.getOrigin().squareDistanceTo(hit);
            if(d < bestD) { bestD = d; best = i; }
        }
        return best;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if(player.isSneaking() && stack.hasTagCompound() && stack.getTagCompound().hasKey("Connection")) {
            if(!world.isRemote) {
                stack.getTagCompound().removeTag("Connection");
                if(stack.getTagCompound().isEmpty()) stack.setTagCompound(null);
                message(player, Lang.translate("message.connection_reset").style(TextFormatting.GRAY));
            }
            return new ActionResult<>(EnumActionResult.SUCCESS, stack);
        }
        return new ActionResult<>(EnumActionResult.PASS, stack);
    }

    public EnumActionResult connect(World world, EntityPlayer player, ItemStack stack, EnumHand hand, BlockWireEndpoint e1, BlockWireEndpoint e2) {
        WorldNetworks nets = GlobalElectricNetworks.getWorldNetworks(world);
        if(e1.equals(e2)) {
            message(player, Lang.translate("message.connection_failed").style(TextFormatting.RED));
            return EnumActionResult.FAIL;
        }
        if(!e1.isValid(world) || !e2.isValid(world)) {
            message(player, Lang.translate("message.connection_failed").style(TextFormatting.RED));
            PowerGrid.LOGGER.error("Connection failed, endpoint not valid: {} {}", e1, e2);
            return EnumActionResult.FAIL;
        }
        if(nets.hasConnection(e1, e2)) {
            message(player, Lang.translate("message.connection_exists").style(TextFormatting.RED));
            return EnumActionResult.FAIL;
        }
        Vec3d p1 = e1.getExactPosition(world), p2 = e2.getExactPosition(world);
        float distance = (float) p1.distanceTo(p2);
        if(distance > type.maximumLength) {
            message(player, Lang.translate("message.connection_too_long").style(TextFormatting.RED));
            return EnumActionResult.FAIL;
        }
        // We round the exact distance between terminals for a more favourable item usage.
        int required = Math.max(Math.round(distance * type.itemsPerMeter), 1);
        if(!player.isCreative() && countItems(player, stack.getItem()) < required) {
            message(player, Lang.translate("message.connection_missing_items").style(TextFormatting.RED));
            return EnumActionResult.FAIL;
        }
        int color = -1;
        ItemStack off = player.getHeldItem(hand == EnumHand.MAIN_HAND ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND);
        if(type.colorable && off.getItem() == Items.DYE)
            color = EnumDyeColor.byDyeDamage(off.getMetadata()).getColorValue();
        nets.addWire(e1, e2, type, required, color);
        if(!player.isCreative())
            removeItems(player, stack.getItem(), required);
        world.playSound(null, p2.x, p2.y, p2.z, SoundEvents.BLOCK_METAL_PLACE, SoundCategory.BLOCKS, 0.5f, 1.4f);
        return EnumActionResult.SUCCESS;
    }

    private static int countItems(EntityPlayer player, Item item) {
        int n = 0;
        for(ItemStack s : player.inventory.mainInventory) if(s.getItem() == item) n += s.getCount();
        for(ItemStack s : player.inventory.offHandInventory) if(s.getItem() == item) n += s.getCount();
        return n;
    }

    private static void removeItems(EntityPlayer player, Item item, int count) {
        for(List<ItemStack> inv : java.util.Arrays.asList(player.inventory.mainInventory, player.inventory.offHandInventory)) {
            for(ItemStack s : inv) {
                if(count <= 0) return;
                if(s.getItem() != item) continue;
                int take = Math.min(count, s.getCount());
                s.shrink(take);
                count -= take;
            }
        }
    }

    static void message(EntityPlayer player, Lang.Builder text) {
        player.sendStatusMessage(text.component(), true);
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(TextFormatting.GRAY + Lang.translate("generic.unit.resistance_per_meter").string() + ": "
                + NumberFormats.formatPrecise(type.resistancePerItem * type.itemsPerMeter) + " Ω/m");
        tooltip.add(TextFormatting.GRAY + "Max: " + NumberFormats.formatPrecise(type.maximumLength) + " m, "
                + NumberFormats.formatPrecise(type.maximumCurrent) + " A");
        if(!type.light)
            tooltip.add(TextFormatting.DARK_GRAY + Lang.translate("tooltip.heavy_wire").string());
        if(stack.hasTagCompound() && stack.getTagCompound().hasKey("Connection"))
            tooltip.add(TextFormatting.YELLOW + Lang.translate("message.connection_next").string());
    }

    @Override
    public boolean hasEffect(ItemStack stack) {
        return stack.hasTagCompound() && stack.getTagCompound().hasKey("Connection");
    }

    // ------------------------------------------------------------------ cutting / using a wire (upstream BaseWireEntity#interact)
    public static void onWireCut(EntityPlayerMP player, WorldNetworks nets, WireConnection w) {
        ItemStack held = player.getHeldItemMainhand();
        Vec3d a = w.endpoint1.getExactPosition(player.world), b = w.endpoint2.getExactPosition(player.world);
        double mx = (a.x + b.x) / 2, my = (a.y + b.y) / 2, mz = (a.z + b.z) / 2;
        if(held.getItem() instanceof WireCutterItem || held.getItem() == Items.SHEARS) {
            boolean correct = held.getItem() instanceof WireCutterItem;
            player.world.playSound(null, mx, my, mz, SoundEvents.ENTITY_SHEEP_SHEAR, SoundCategory.PLAYERS, 0.75f, 1.25f);
            double I = Math.abs(w.current());
            float threshold = ModdedConfigs.server().electricity.wireCutDamageCurrentThreshold.getF();
            if(!correct)
                threshold *= 0.5f;
            if(I >= threshold && !w.type.insulated)
                player.attackEntityFrom(new DamageSource("live_wire_cutting").setDamageBypassesArmor(), (float) (I / threshold));
            if(!correct) {
                // shears waste a quarter of the wire
                var shortened = new WireConnection(w.id, w.endpoint1, w.endpoint2, w.type, (int) (w.itemCount * 0.75f), w.color);
                nets.removeWire(w, false);
                dropItems(player.world, shortened, mx, my, mz);
                held.damageItem(1, player);
            } else {
                nets.removeWire(w, true);
                held.damageItem(1, player);
            }
        } else if(held.getItem() == Items.DYE && w.type.colorable) {
            int color = EnumDyeColor.byDyeDamage(held.getMetadata()).getColorValue();
            nets.removeWire(w, false);
            nets.addWire(w.endpoint1, w.endpoint2, w.type, w.itemCount, color);
            if(!player.isCreative()) held.shrink(1);
        } else if(held.getItem() instanceof org.patryk3211.powergrid.equipment.MultimeterItem) {
            // clamp the wire: the multimeter switches to current mode and keeps reading it (upstream MultimeterItem#useOnWire)
            org.patryk3211.powergrid.equipment.MultimeterItem.useOnWire(player, held, w, new Vec3d(mx, my, mz));
        }
    }

    private static void dropItems(World world, WireConnection w, double x, double y, double z) {
        var item = itemFor(w.type);
        if(item == null || w.itemCount <= 0) return;
        for(int left = w.itemCount; left > 0; left -= 64) {
            var e = new net.minecraft.entity.item.EntityItem(world, x, y, z, new ItemStack(item, Math.min(left, 64)));
            e.setDefaultPickupDelay();
            world.spawnEntity(e);
        }
    }
}
