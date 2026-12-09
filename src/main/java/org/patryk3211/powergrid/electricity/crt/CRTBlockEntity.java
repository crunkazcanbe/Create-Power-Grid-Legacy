/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.crt;

import net.minecraft.block.state.IBlockState;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.collections.PGRegistry;
import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.electricity.sim.special.SamplingWire;
import org.patryk3211.powergrid.utility.Mth;

import javax.annotation.Nullable;
import java.util.List;

public class CRTBlockEntity extends ElectricBlockEntity {
    private SamplingWire xDeflect, yDeflect;
    private ElectricWire heater, gridCathode;
    private SamplingWire anodeCathode;

    // These are only needed on the client. CRT state is not persistent nor synchronized.
    public float[] xPoints = new float[0];
    public float[] yPoints = new float[0];
    public float[] brightness = new float[0];
    protected EnumDyeColor traceColor = EnumDyeColor.RED;
    public int head;

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        electricBehaviour.setSyncAppender(ElectricBehaviour.CompoundAppender.of(xDeflect, yDeflect, anodeCathode));
    }

    public static int configSampleCount() {
        return PowerGrid.proxy.clientWorld() != null ? ModdedConfigs.client().crtPointCount.get() : 1;
    }

    public int ticks() {
        var ticksX = xDeflect.getNetwork() == null ? 1 : xDeflect.getNetwork().getMultiTick();
        var ticksY = yDeflect.getNetwork() == null ? 1 : yDeflect.getNetwork().getMultiTick();
        return Math.max(ticksX, ticksY);
    }

    public int sampleCount() {
        return configSampleCount() * ticks();
    }

    public EnumDyeColor getColor() {
        return traceColor;
    }

    /** all three CRT blocks share the bare CRT's numbers */
    @Override
    public float resistance(String suffix) {
        return BlockValues.resistance(PGRegistry.block("crt"), suffix);
    }

    @Override
    public boolean isNoisy() {
        return false;
    }

    /** encasing swaps the block: keep this tile (and its wires) */
    @Override
    public boolean shouldRefresh(World world, BlockPos pos, IBlockState oldState, IBlockState newState) {
        return !(oldState.getBlock() instanceof CRTBlock && newState.getBlock() instanceof CRTBlock);
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.setInteger("Color", traceColor.ordinal());
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        traceColor = tag.hasKey("Color") ? EnumDyeColor.values()[tag.getInteger("Color") & 15] : EnumDyeColor.RED;
    }

    private static float[] resample(int newSize, float[] old) {
        var sampleBuffer = new float[newSize];
        if(old.length == 0)
            return sampleBuffer;
        for(int i = 0; i < sampleBuffer.length; ++i) {
            float oldI = (float) i / sampleBuffer.length * old.length;
            int i0 = Mth.clamp(Mth.floor(oldI), 0, old.length - 1);
            int i1 = Mth.clamp(Mth.ceil(oldI), 0, old.length - 1);
            float weight = oldI - i0;
            sampleBuffer[i] = old[i0] * (1.0f - weight) + old[i1] * weight;
        }
        return sampleBuffer;
    }

    private void resample(int newSize) {
        int oldSize = xPoints.length;
        xPoints = resample(newSize, xPoints);
        yPoints = resample(newSize, yPoints);
        brightness = resample(newSize, brightness);
        if(oldSize == 0) {
            head = 0;
            return;
        }
        head = (int) ((float) head / oldSize * newSize);
        if(head < 0) head = 0;
        if(head >= newSize) head = newSize - 1;
    }

    /** the client network never "converges" (no solving there), so only the server checks it */
    private boolean converged(AbstractElectricWire w) {
        return world.isRemote || w.isConverged();
    }

    private void updateGun() {
        // Simplified electron tube model
        var Vgk = gridCathode.potentialDifference();
        var ival = Math.min(Vgk, 0) + anodeCathode.potentialDifference() / 100;
        // 1 amp is the target current for normal operation. 0.8 amps is the minimum current.
        var heaterPower = Math.abs(heater.current());
        heaterPower = heaterPower < 0.8 ? 0 : Math.min(heaterPower * heaterPower, 1.2f);
        // Heater power affects the electron gun current.
        var R = (ival <= 0 || heaterPower <= 0) ? 0 : (anodeCathode.potentialDifference() / (ival * 0.01f * heaterPower));
        anodeCathode.setResistance(R <= 0 ? 1 / SwitchedWire.OFF_CONDUCTANCE : R);
    }

    @Override
    public void electricalTick() {
        applyPower(xDeflect);
        applyPower(yDeflect);
        applyPower(heater);
        updateGun();
    }

    @Override
    public void tick() {
        super.tick();
        if(xDeflect == null)
            return;
        if(world.isRemote) {
            // 100 mA is needed for max brightness. 50 mA is the minimum current.
            if((!converged(xDeflect) || !converged(yDeflect) || !converged(anodeCathode))
                    && !ModdedConfigs.server().electricity.plotterRecordNonconvergence.get())
                return;
            int newSize = sampleCount();
            if(newSize != xPoints.length)
                resample(newSize);
            int ticks = anodeCathode.samples == null ? 1 : anodeCathode.samples.length;
            for(int i = 0; i < ticks; ++i) {
                double bV = anodeCathode.samples == null ? anodeCathode.potentialDifference() : anodeCathode.samples[i];
                double xV = xDeflect.samples == null ? xDeflect.potentialDifference() : xDeflect.samples[i];
                double yV = yDeflect.samples == null ? yDeflect.potentialDifference() : yDeflect.samples[i];
                brightness[head] = (float) Mth.clamp((bV / anodeCathode.getResistance() - 0.05) / 0.05, 0, 1.5);
                xPoints[head] = (float) Mth.clamp(xV / xDeflect.getResistance() / 0.5, -1, 1);
                yPoints[head] = (float) Mth.clamp(yV / yDeflect.getResistance() / 0.5, -1, 1);
                head = (head + 1) % brightness.length;
            }
            updateGun();
        }
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(7);
        float R = resistance("coils");
        xDeflect = new SamplingWire(R, builder.terminalNode(4), builder.terminalNode(6));
        yDeflect = new SamplingWire(R, builder.terminalNode(5), builder.terminalNode(6));
        builder.add(xDeflect);
        builder.add(yDeflect);

        gridCathode = builder.connect(1e+6f, builder.terminalNode(2), builder.terminalNode(0));
        heater = builder.connect(resistance("heater"), builder.terminalNode(1), builder.terminalNode(0));
        anodeCathode = new SamplingWire(1e+6f, builder.terminalNode(3), builder.terminalNode(0));
        builder.add(anodeCathode);
    }

    public void setColor(EnumDyeColor color) {
        traceColor = color;
        notifyUpdate();
    }
}
