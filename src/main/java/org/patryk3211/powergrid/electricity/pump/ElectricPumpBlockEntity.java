/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * the pipe walk is Create Legacy+'s mechanical pump algorithm (TileEntityMechanicalPump), driven by electrical power.
 */
package org.patryk3211.powergrid.electricity.pump;

import net.minecraft.block.BlockLiquid;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandler;
import nl.melonstudios.create.block.fluid.IPipe;
import org.patryk3211.powergrid.base.IHaveGoggleInformation;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.utility.Lang;

import javax.annotation.Nullable;
import java.util.*;

public class ElectricPumpBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation {
    private static final int MAX_PIPES = 128;
    protected ElectricWire pumpElement;

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        float power = 256 / ModdedConfigs.server().electricity.electricPumpPower.getF();
        return ThermalBehaviour.forMaxPower(this, 1.0f, power * 1.2f);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        pumpElement = builder.connect(resistance(), builder.terminalNode(0), builder.terminalNode(1));
    }

    @Override
    public void electricalTick() {
        applyPower(pumpElement);
    }

    public static int getRange() {
        return ModdedConfigs.server().electricity.electricPumpRange.get();
    }

    /** pump "RPM" from power: P * electricPumpPower, capped */
    public int getSpeed() {
        if(pumpElement == null) return 0;
        return (int) Math.min(pumpElement.power() * ModdedConfigs.server().electricity.electricPumpPower.get(),
                ModdedConfigs.server().electricity.electricPumpMaxSpeed.getF());
    }

    @Override
    public void tick() {
        super.tick();
        if(isVirtual() || world == null || world.isRemote) return;
        float speed = getSpeed();
        if(speed == 0 || world.getTotalWorldTime() % 5 != 0) return;
        EnumFacing out = world.getBlockState(pos).getValue(ElectricPumpBlock.FACING);
        int rate = Math.max(10, (int) (Math.abs(speed) * 2.5F));
        Ends src = ends(out.getOpposite()), dst = ends(out);
        if(dst.handlers.isEmpty()) return;
        int left = rate;
        if(src.water) {
            int moved = push(new FluidStack(FluidRegistry.WATER, left), dst, null);
            left -= moved;
        }
        for(IFluidHandler s : src.handlers) {
            if(left <= 0) break;
            FluidStack can = s.drain(left, false);
            if(can == null || can.amount <= 0) continue;
            int moved = push(can, dst, s);
            if(moved > 0) {
                FluidStack d = can.copy();
                d.amount = moved;
                s.drain(d, true);
                left -= moved;
            }
        }
    }

    private int push(FluidStack fs, Ends dst, @Nullable IFluidHandler from) {
        int moved = 0;
        for(IFluidHandler d : dst.handlers) {
            if(d == from || moved >= fs.amount) continue;
            FluidStack part = fs.copy();
            part.amount = fs.amount - moved;
            moved += d.fill(part, true);
        }
        return moved;
    }

    private static final class Ends {
        final List<IFluidHandler> handlers = new ArrayList<>();
        boolean water;
    }

    private Ends ends(EnumFacing side) {
        Ends e = new Ends();
        Deque<BlockPos> todo = new ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        seen.add(pos);
        BlockPos start = pos.offset(side);
        IBlockState first = world.getBlockState(start);
        if(first.getBlock() instanceof IPipe pipe && !(first.getBlock() instanceof ElectricPumpBlock)) {
            if(!pipe.canFlowTowards(world, start, first, side.getOpposite())) return e;
            seen.add(start);
            todo.add(start);
        } else endpoint(start, side, e);
        int range = getRange();
        while(!todo.isEmpty() && seen.size() < Math.min(MAX_PIPES, range * 4)) {
            BlockPos p = todo.poll();
            IBlockState here = world.getBlockState(p);
            for(EnumFacing f : EnumFacing.VALUES) {
                BlockPos n = p.offset(f);
                if(seen.contains(n)) continue;
                if(!((IPipe) here.getBlock()).canFlowTowards(world, p, here, f)) continue;
                IBlockState s = world.getBlockState(n);
                if(s.getBlock() instanceof ElectricPumpBlock) continue;          // pumps split networks
                if(s.getBlock() instanceof IPipe np) {
                    if(np.canFlowTowards(world, n, s, f.getOpposite())) { seen.add(n); todo.add(n); }
                    continue;
                }
                if(endpoint(n, f, e)) seen.add(n);
            }
        }
        return e;
    }

    private boolean endpoint(BlockPos p, EnumFacing dir, Ends e) {
        IBlockState s = world.getBlockState(p);
        if(s.getBlock() instanceof IPipe) return false;
        if(s.getBlock() == Blocks.WATER && s.getValue(BlockLiquid.LEVEL) == 0) { e.water = true; return true; }
        TileEntity te = world.getTileEntity(p);
        if(te == null || !te.hasCapability(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, dir.getOpposite())) return s.getBlock() != Blocks.AIR;
        IFluidHandler h = te.getCapability(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, dir.getOpposite());
        if(h != null && !e.handlers.contains(h)) e.handlers.add(h);
        return true;
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        Lang.translate("gui.electric_pump.info_header").forGoggles(tooltip);
        Lang.text(getSpeed() + " RPM").style(net.minecraft.util.text.TextFormatting.AQUA).forGoggles(tooltip, 1);
        return true;
    }
}
