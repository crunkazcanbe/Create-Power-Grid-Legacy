/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * probes are wire endpoints in the stack NBT (voltage mode) or a clamped hanging wire id (current mode).
 */
package org.patryk3211.powergrid.equipment;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.info.ElectricTooltips;
import org.patryk3211.powergrid.electricity.info.IHaveElectricProperties;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.WireConnection;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.Unit;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Multimeter: right-click two terminals (positive, then negative) to read the voltage between them; right-click a hanging
 * wire to clamp it and read its current. Sneak + right-click clears the probes.
 */
public class MultimeterItem extends Item implements IHaveElectricProperties {
    public MultimeterItem() {
        setMaxStackSize(1);
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        if(player.isSneaking() || hand != EnumHand.MAIN_HAND)
            return EnumActionResult.PASS;
        IBlockState state = world.getBlockState(pos).getActualState(world, pos);
        var electric = IElectric.getAt(world, pos);
        if(electric == null)
            return EnumActionResult.PASS;
        int terminal = electric.terminalIndexAt(state, new Vec3d(hitX, hitY, hitZ));
        if(terminal < 0)
            return EnumActionResult.PASS;
        if(world.isRemote)
            return EnumActionResult.SUCCESS;
        var endpoint = new BlockWireEndpoint(pos, terminal);
        GlobalElectricNetworks.getWorldNetworks(world).putInNetwork(endpoint);
        return onTerminal(endpoint, player.getHeldItem(hand));
    }

    /** clamp a hanging wire (server, from the wire tool packet) */
    public static void useOnWire(EntityPlayer player, ItemStack stack, WireConnection wire, Vec3d point) {
        if(!(stack.getItem() instanceof MultimeterItem m))
            return;
        if(m.getMode(stack) != 1)
            m.setMode(stack, 1);
        var data = m.getModeData(stack);
        data.setFloat("X", (float) point.x);
        data.setFloat("Y", (float) point.y);
        data.setFloat("Z", (float) point.z);
        data.setLong("Wire", wire.id);
    }

    @Override
    public void onUpdate(ItemStack stack, World level, Entity entity, int slotId, boolean isSelected) {
        if(level.isRemote || !stack.hasTagCompound())
            return;
        var data = getModeData(stack);
        float maxDistance = ModdedConfigs.server().equipment.multimeterDistance.getF();
        switch(getMode(stack)) {
            case 0 -> {
                for(String key : new String[]{"Pos", "Neg"}) {
                    var e = data.hasKey(key) ? IWireEndpoint.deserialize(data.getCompoundTag(key)) : null;
                    if(e == null) continue;
                    if(e.getExactPosition(level).distanceTo(entity.getPositionVector()) > maxDistance || !e.isValid(level)) {
                        disconnected(entity);
                        data.removeTag(key);
                    }
                }
            }
            case 1 -> {
                if(data.hasKey("Wire") && !GlobalElectricNetworks.getWorldNetworks(level).wires.containsKey(data.getLong("Wire"))) {
                    disconnected(entity);
                    stack.getTagCompound().removeTag("ModeData");
                } else if(data.hasKey("X")) {
                    var point = new Vec3d(data.getFloat("X"), data.getFloat("Y"), data.getFloat("Z"));
                    if(point.distanceTo(entity.getPositionVector()) > maxDistance) {
                        disconnected(entity);
                        stack.getTagCompound().removeTag("ModeData");
                    }
                }
            }
            default -> { }
        }
    }

    private static void disconnected(Entity entity) {
        if(entity instanceof EntityPlayer player)
            player.sendStatusMessage(Lang.translate("message.multimeter_disconnected").style(TextFormatting.GRAY).component(), true);
    }

    // 0 = Voltage, 1 = Current
    public int getMode(ItemStack stack) {
        if(!stack.hasTagCompound() || !stack.getTagCompound().hasKey("Mode"))
            return -1;
        return stack.getTagCompound().getInteger("Mode");
    }

    public void setMode(ItemStack stack, int mode) {
        if(!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
        var tag = stack.getTagCompound();
        tag.setInteger("Mode", mode);
        tag.removeTag("ModeData");
    }

    public NBTTagCompound getModeData(ItemStack stack) {
        if(!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
        var tag = stack.getTagCompound();
        if(!tag.hasKey("ModeData"))
            tag.setTag("ModeData", new NBTTagCompound());
        return tag.getCompoundTag("ModeData");
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World level, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if(player.isSneaking() && hand == EnumHand.MAIN_HAND) {
            if(!level.isRemote) {
                stack.setTagCompound(null);
                disconnected(player);
            }
            return new ActionResult<>(EnumActionResult.SUCCESS, stack);
        }
        return new ActionResult<>(EnumActionResult.PASS, stack);
    }

    private EnumActionResult onTerminal(IWireEndpoint endpoint, ItemStack stack) {
        if(getMode(stack) != 0)
            setMode(stack, 0);
        var data = getModeData(stack);
        for(String key : new String[]{"Pos", "Neg"}) {
            if(data.hasKey(key) && endpoint.equals(IWireEndpoint.deserialize(data.getCompoundTag(key)))) {
                data.removeTag(key);
                return EnumActionResult.SUCCESS;
            }
        }
        if(data.hasKey("Pos") && data.hasKey("Neg"))
            return EnumActionResult.PASS;
        data.setTag(data.hasKey("Pos") ? "Neg" : "Pos", endpoint.serialize());
        return EnumActionResult.SUCCESS;
    }

    @Nullable
    public IWireEndpoint probe(ItemStack stack, String key) {
        var data = getModeData(stack);
        return data.hasKey(key) ? IWireEndpoint.deserialize(data.getCompoundTag(key)) : null;
    }

    /** voltage (mode 0) or current (mode 1); read on the client from the synced network state */
    public float getMeasurement(World level, ItemStack stack) {
        var data = getModeData(stack);
        return switch(getMode(stack)) {
            case 0 -> {
                var pos = probe(stack, "Pos");
                var neg = probe(stack, "Neg");
                if(pos == null || neg == null || !pos.isValid(level) || !neg.isValid(level))
                    yield 0;
                var posNode = pos.getNode(level);
                var negNode = neg.getNode(level);
                if(posNode == null || negNode == null)
                    yield 0;
                yield (float) (posNode.getVoltage() - negNode.getVoltage());
            }
            case 1 -> {
                var w = GlobalElectricNetworks.getWorldNetworks(level).wires.get(data.getLong("Wire"));
                if(w == null) yield 0;
                yield (float) (level.isRemote ? w.clientCurrent : w.current());
            }
            default -> 0;
        };
    }

    @Nullable
    public String getText(World level, ItemStack stack) {
        var measurement = getMeasurement(level, stack);
        return switch(getMode(stack)) {
            case 0 -> {
                float maxVolt = ModdedConfigs.server().equipment.multimeterVoltage.getF();
                Lang.Builder v = measurement > maxVolt ? Lang.text(">" + maxVolt + " ").add(Unit.VOLTAGE.get())
                        : measurement < -maxVolt ? Lang.text("<-" + maxVolt + " ").add(Unit.VOLTAGE.get())
                        : Unit.VOLTAGE.formatWithPrefixes(measurement);
                yield TextFormatting.GRAY + Lang.translate("tooltip.multimeter.voltage").string() + TextFormatting.BLUE + v.string();
            }
            case 1 -> {
                float maxAmp = ModdedConfigs.server().equipment.multimeterCurrent.getF();
                Lang.Builder c = measurement > maxAmp ? Lang.text(">" + maxAmp + " ").add(Unit.CURRENT.get())
                        : measurement < -maxAmp ? Lang.text("<-" + maxAmp + " ").add(Unit.CURRENT.get())
                        : Unit.CURRENT.formatWithPrefixes(measurement);
                yield TextFormatting.GRAY + Lang.translate("tooltip.multimeter.current").string() + TextFormatting.YELLOW + c.string();
            }
            default -> null;
        };
    }

    public float getDial(World level, ItemStack stack) {
        float measurement = getMeasurement(level, stack);
        float value = Math.abs(switch(getMode(stack)) {
            case 0 -> measurement / ModdedConfigs.server().equipment.multimeterVoltage.getF();
            case 1 -> measurement / ModdedConfigs.server().equipment.multimeterCurrent.getF();
            default -> 0;
        });
        if(value > 1)
            return 1 + level.rand.nextFloat() * 0.125f;
        return value;
    }

    @Override
    public void appendProperties(ItemStack stack, @Nullable EntityPlayer player, List<String> tooltip) {
        ElectricTooltips.voltageMax(ModdedConfigs.server().equipment.multimeterVoltage.getF(), tooltip);
        ElectricTooltips.currentMax(ModdedConfigs.server().equipment.multimeterCurrent.getF(), tooltip);
    }
}
