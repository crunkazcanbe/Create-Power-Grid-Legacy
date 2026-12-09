/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.info.customdisplay;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.base.BehaviourType;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.ISmartTile;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.Unit;

import javax.annotation.Nullable;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Custom readout of a meter: a formula of the measured value (x, or named variables like I / V), a unit and SI prefixes.
 * Right-click the meter with a name tag to edit it.
 */
public class CustomDisplayBehaviour extends BlockEntityBehaviour {
    public static final BehaviourType<CustomDisplayBehaviour> TYPE = new BehaviourType<>("custom_display");
    /** PGGui id of the editor screen */
    public static final int GUI_ID = 110;   // 100-103 = circuit design table + board

    protected String equationStr;
    protected Expression expr;
    protected Unit unit;
    public String unitStr;
    protected boolean prefixes;

    @Nullable
    private final Supplier<Float> maxValue;
    private final Function<Float, TextFormatting> color;

    public CustomDisplayBehaviour(ISmartTile be, Unit unit,
                                  boolean prefixes, @Nullable Supplier<Float> maxValue, Function<Float, TextFormatting> color,
                                  String defaultEquation) {
        super(be);
        this.unit = unit;
        this.prefixes = prefixes;
        this.maxValue = maxValue;
        this.color = color;
        this.equationStr = defaultEquation;
        this.expr = Expression.parse(equationStr);
    }

    /** name tag right-click: opens the editor (client side, no container) */
    public static boolean use(World level, BlockPos pos, EntityPlayer player, EnumHand hand) {
        if(player.getHeldItem(hand).getItem() != Items.NAME_TAG)
            return false;
        var behaviour = BlockEntityBehaviour.get(level, pos, TYPE);
        if(behaviour == null)
            return false;
        if(level.isRemote)
            player.openGui(PowerGrid.instance, GUI_ID, level, pos.getX(), pos.getY(), pos.getZ());
        return true;
    }

    public String getEquation() { return equationStr; }
    @Nullable public Unit getUnit() { return unit; }
    public boolean usesPrefixes() { return prefixes; }

    public Lang.Builder format(float baseValue, @Nullable IVarSet variables) {
        if(expr == null) {
            return Lang.translate("gui.invalid_equation")
                    .style(TextFormatting.RED);
        }
        String line = "";
        if(maxValue != null) {
            if (Math.abs(baseValue) > maxValue.get()) {
                line += baseValue >= 0 ? "> " : "< ";
                if (baseValue < 0)
                    baseValue = -maxValue.get();
                else
                    baseValue = maxValue.get();
            }
        }
        final float base = baseValue;
        var evaluatedValue = variables != null ? expr.eval(variables) : expr.eval(base);
        if(evaluatedValue >= 0)
            line += " ";
        String prefix;
        if(prefixes) {
            var abs = Math.abs(evaluatedValue);
            if (abs < 1) {
                evaluatedValue *= 1000;
                prefix = "m";
            } else if (abs < 1000) {
                prefix = "";
            } else if (abs < 1000000) {
                evaluatedValue /= 1000;
                prefix = "k";
            } else {
                evaluatedValue /= 1000000;
                prefix = "M";
            }
        } else {
            prefix = "";
        }
        line += String.format("%.2f %s", evaluatedValue, prefix);
        var component = Lang.text(line)
                .style(color.apply(Math.abs(baseValue)));
        if(unit != null) {
            component.add(unit.get());
        } else if(unitStr != null) {
            component.text(unitStr);
        }
        return component;
    }

    @Override
    public void read(NBTTagCompound nbt, boolean clientPacket) {
        super.read(nbt, clientPacket);
        if(nbt.hasKey("Fmt", 10)) {
            var tag = nbt.getCompoundTag("Fmt");
            equationStr = tag.getString("Eq");
            if(equationStr.isEmpty())
                equationStr = "x";
            expr = Expression.tryParse(equationStr).orElse(null);
            if(tag.hasKey("Unit")) {
                unit = Unit.values()[tag.getByte("Unit")];
            } else if(tag.hasKey("UnitS")) {
                unit = null;
                unitStr = tag.getString("UnitS");
            }
            prefixes = tag.getBoolean("Prefix");
        }
    }

    @Override
    public void write(NBTTagCompound nbt, boolean clientPacket) {
        super.write(nbt, clientPacket);
        var tag = new NBTTagCompound();
        if(unit == null && unitStr != null) {
            tag.setString("UnitS", unitStr);
        } else if(unit != null) {
            tag.setByte("Unit", (byte) unit.ordinal());
        }
        tag.setString("Eq", equationStr);
        tag.setBoolean("Prefix", prefixes);
        nbt.setTag("Fmt", tag);
    }

    @Override
    public BehaviourType<?> getType() {
        return TYPE;
    }

    public void set(String equation, @Nullable Unit unit, @Nullable String unitStr, boolean usePrefixes) {
        this.equationStr = equation;
        this.expr = Expression.tryParse(equationStr).orElse(null);
        this.unit = unit;
        this.unitStr = unitStr;
        this.prefixes = usePrefixes;
        blockEntity.self().markDirty();
        blockEntity.sendData();
    }
}
