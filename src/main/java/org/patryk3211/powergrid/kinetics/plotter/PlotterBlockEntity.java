/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.plotter;

import net.minecraft.item.EnumDyeColor;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagFloat;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.common.util.Constants;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.IHaveGoggleInformation;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.electricity.base.ElectricKineticBlockEntity;
import org.patryk3211.powergrid.electricity.gauge.GaugeValueBehaviour;
import org.patryk3211.powergrid.electricity.info.customdisplay.CustomDisplayBehaviour;
import org.patryk3211.powergrid.electricity.sim.special.SamplingWire;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.Mth;
import org.patryk3211.powergrid.utility.Unit;

import javax.annotation.Nonnull;
import java.util.List;

public class PlotterBlockEntity extends ElectricKineticBlockEntity implements IHaveGoggleInformation {
    private static final float[] MAX_VALUES = new float[] { 2, 20, 200, 2000 };

    private GaugeValueBehaviour gaugeValue;
    public CustomDisplayBehaviour displayBehaviour;
    public float maxValue = MAX_VALUES[0];

    private SamplingWire wire;
    public float[] sampleBuffer = new float[40];
    public int head;

    protected float headTarget = 0;
    public float headPosition = 0;
    public float prevHeadPosition = 0;
    @Nonnull
    public EnumDyeColor color = EnumDyeColor.BLACK;

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        electricBehaviour.setSyncAppender(wire);
        gaugeValue = new GaugeValueBehaviour(Lang.translateDirect("devices.gauge.voltage"), Unit.VOLTAGE, MAX_VALUES, this);
        gaugeValue.onFace((t, face) -> {
            var s = getBlockState();
            return s != null && s.getBlock() instanceof PlotterBlock && face.getAxis() == s.getValue(PlotterBlock.HORIZONTAL_FACING).getAxis();
        });
        gaugeValue.withCallback(i -> {
            maxValue = MAX_VALUES[i];
            sendData();
        });
        behaviours.add(gaugeValue);
        displayBehaviour = new CustomDisplayBehaviour(this, Unit.VOLTAGE, true, () -> maxValue, value -> TextFormatting.AQUA, "x");
        behaviours.add(displayBehaviour);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        // 20 kilo-ohm "impedance".
        builder.setTerminalCount(2);
        wire = new SamplingWire(20e3f, builder.terminalNode(0), builder.terminalNode(1));
        builder.add(wire);
    }

    /** stress impact from the config (upstream CStress.setImpact(2.0)) */
    @Override
    public float calculateImpact() {
        return this.lastStressApplied = BlockValues.impact(getBlockType());
    }

    public boolean isSpeedRequirementFulfilled() {
        return Math.abs(getSpeed()) >= 16;
    }

    public float getAnimationSpeed() {
        if(!isSpeedRequirementFulfilled())
            return 0;
        return -Math.abs(getSpeed());
    }

    @Override
    public void onSpeedChanged(float previousSpeed) {
        super.onSpeedChanged(previousSpeed);
        if(!isSpeedRequirementFulfilled() || wire == null)
            return;
        var ticks = wire.getNetwork() == null ? 1 : wire.getNetwork().getMultiTick();
        resample((int) (128 / Math.abs(getSpeed()) * 40 * ticks));
    }

    private void resample(int newSize) {
        var old = sampleBuffer;
        sampleBuffer = new float[Math.max(1, newSize)];
        if(old.length == 0) {
            head = 0;
            return;
        }
        for(int i = 0; i < sampleBuffer.length; ++i) {
            float oldI = (float) i / sampleBuffer.length * old.length;
            int i0 = Mth.clamp(Mth.floor(oldI), 0, old.length - 1);
            int i1 = Mth.clamp(Mth.ceil(oldI), 0, old.length - 1);
            float weight = oldI - i0;
            sampleBuffer[i] = old[i0] * (1.0f - weight) + old[i1] * weight;
        }
        head = (int) ((float) head / old.length * sampleBuffer.length);
        if(head < 0) head = 0;
        if(head >= sampleBuffer.length) head = sampleBuffer.length - 1;
    }

    @Override
    protected void read(NBTTagCompound compound, boolean clientPacket) {
        super.read(compound, clientPacket);
        if(compound.hasKey("Samples")) {
            var samples = compound.getTagList("Samples", Constants.NBT.TAG_FLOAT);
            sampleBuffer = new float[Math.max(1, samples.tagCount())];
            for(int i = 0; i < samples.tagCount(); ++i)
                sampleBuffer[i] = samples.getFloatAt(i);
            head = compound.getInteger("Head") % sampleBuffer.length;
        }
        maxValue = MAX_VALUES[gaugeValue.getValue()];
        color = EnumDyeColor.byMetadata(compound.getInteger("Color"));
    }

    @Override
    protected void write(NBTTagCompound compound, boolean clientPacket) {
        super.write(compound, clientPacket);
        var samples = new NBTTagList();
        for(float v : sampleBuffer) samples.appendTag(new NBTTagFloat(v));
        compound.setTag("Samples", samples);
        compound.setInteger("Head", head);
        compound.setInteger("Color", color.getMetadata());
    }

    @Override
    public void tick() {
        super.tick();
        prevHeadPosition = headPosition;
        if(wire == null || !isSpeedRequirementFulfilled())
            return;
        // the client network does not solve, so convergence is only checked on the server
        if(!world.isRemote && !wire.isConverged() && !ModdedConfigs.server().electricity.plotterRecordNonconvergence.get())
            return;
        var ticks = wire.samples == null ? 1 : wire.samples.length;
        int newSize = (int) (128 / Math.abs(getSpeed()) * 40 * ticks);
        if(newSize != sampleBuffer.length)
            resample(newSize);

        headTarget = 0;
        for(int i = 0; i < ticks; ++i) {
            var voltage = wire.samples == null ? wire.potentialDifference() : wire.samples[i];
            float sampleValue = Mth.clamp((float) (voltage / maxValue), -1, 1);
            sampleBuffer[head] = sampleValue;
            head = (head + 1) % sampleBuffer.length;
            headTarget += sampleValue / ticks;
        }
        headPosition += (headTarget - headPosition) * 0.9f;
        markDirty();
    }

    public void setColor(EnumDyeColor dyeColor) {
        this.color = dyeColor;
        markDirty();
        sendData();
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        return PowerGrid.proxy.clientWorld() != null && org.patryk3211.powergrid.client.meters.PlotterHover.readout(this, tooltip);
    }
}
