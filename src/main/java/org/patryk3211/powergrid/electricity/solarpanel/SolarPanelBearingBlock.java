/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.solarpanel;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import nl.melonstudios.create.block.actor.BlockBearingBase;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.base.ITerminalPlacement;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Solar Panel Bearing (upstream SolarPanelBearingBlock): a Create bearing that carries solar panels. Glue panels to its
 * face, click it (or turn its shaft) to assemble, then turn it (a clock / sequenced gearshift) to follow the sun; its two
 * terminals give the power of every panel on the contraption, wired in series.
 */
public class SolarPanelBearingBlock extends BlockBearingBase implements IElectric {
    private static final TerminalBoundingBox[] TERMINALS = {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 9, 13, 10, 12, 16, 13).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.NEGATIVE, 4, 13, 10, 7, 16, 13).withColor(IDecoratedTerminal.BLUE)
    };
    private final Map<EnumFacing, TerminalBoundingBox[]> byFacing = new EnumMap<>(EnumFacing.class);

    public SolarPanelBearingBlock() {
        for(EnumFacing f : EnumFacing.values()) {
            TerminalBoundingBox[] t = new TerminalBoundingBox[TERMINALS.length];
            for(int i = 0; i < t.length; i++) {
                t[i] = switch(f) {
                    case NORTH -> TERMINALS[i];
                    case SOUTH -> TERMINALS[i].rotateAroundY(180);
                    case EAST -> TERMINALS[i].rotateAroundY(90);
                    case WEST -> TERMINALS[i].rotateAroundY(-90);
                    case UP -> TERMINALS[i].rotateAroundX(-90);
                    case DOWN -> TERMINALS[i].rotateAroundX(90);
                };
            }
            byFacing.put(f, t);
        }
    }

    @Override
    public int terminalCount() {
        return 2;
    }

    @Override
    public ITerminalPlacement terminal(IBlockState state, int index) {
        var t = byFacing.get(state.getValue(FACING));
        return index < 0 || index >= t.length ? null : t[index];
    }

    @Nullable
    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new SolarPanelBearingBlockEntity();
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(TextFormatting.GRAY + "Glue solar panels to its face, assemble, and turn it toward the sun.");
        tooltip.add(TextFormatting.GRAY + "All panels on it are wired in series.");
    }

    @Override
    public List<String> getGoggleInfo(World world, net.minecraft.util.math.BlockPos pos, IBlockState state) {
        List<String> l = super.getGoggleInfo(world, pos, state);
        if(world.getTileEntity(pos) instanceof SolarPanelBearingBlockEntity be) {
            l = new java.util.ArrayList<>(l);
            be.addToGoggleTooltip(l, false);
        }
        return l;
    }
}
