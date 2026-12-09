/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.creative;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.text.TextFormatting;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.IHaveGoggleInformation;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.sim.node.CurrentSourceNode;
import org.patryk3211.powergrid.electricity.sim.node.ProvidedVoltageSourceCoupling;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.Unit;

import java.util.List;

public class CreativeSourceBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation {
    private CreativeSourceValueBehaviour value;

    private CurrentSourceNode currentSourceNode;
    private ProvidedVoltageSourceCoupling voltageSourceNode;

    private boolean overwrite = false;
    private boolean voltageSource;

    private float dc = 0;
    private float amplitude = 0;
    private float frequency = 0;
    private float time;

    private float sine() {
        float out = (float) (Math.sin(2 * Math.PI * frequency * time) * amplitude) + dc;
        time += 0.05f / ModdedConfigs.server().electricity.solver.multiTicks.get();
        return out;
    }

    private boolean isVoltageBlock() {
        var s = getBlockState();
        return s != null && s.getBlock() instanceof CreativeSourceBlock b && b.voltage;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        final float multiplier = voltageSource ? 1.0f : 0.1f;
        var label = voltageSource ? Lang.translateDirect("devices.creative.voltage") : Lang.translateDirect("devices.creative.current");
        value = new CreativeSourceValueBehaviour(label, this, multiplier);
        value.onFace((be, dir) -> dir.getAxis() != EnumFacing.Axis.Y);
        value.withMultipliedCallback(f -> {
            if(!overwrite)
                setValue(f);
        });
        behaviours.add(value);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        var positive = builder.terminalNode(0);
        var negative = builder.terminalNode(1);

        if(isVoltageBlock()) {
            voltageSource = true;
            voltageSourceNode = new ProvidedVoltageSourceCoupling(positive, negative, 1e-4f);
            builder.add(voltageSourceNode);
        } else {
            voltageSource = false;
            currentSourceNode = builder.addInternalNode(CurrentSourceNode.class);
            // Transformer needs some resistance for solver to work correctly with the current source.
            builder.couple(1, 1e-4f, currentSourceNode, positive, negative);
        }
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        if(tag.hasKey("Overwrite"))
            overwrite = tag.getBoolean("Overwrite");
        if(tag.hasKey("Freq")) {
            setValue(tag.getFloat("NodeValue"), tag.getFloat("Freq"), tag.getFloat("DC"));
        } else if(tag.hasKey("NodeValue")) {
            setValue(tag.getFloat("NodeValue"));
        }
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        if(overwrite)
            tag.setBoolean("Overwrite", true);
        if(frequency != 0) {
            tag.setFloat("NodeValue", amplitude);
            tag.setFloat("Freq", frequency);
            tag.setFloat("DC", dc);
        } else {
            tag.setFloat("NodeValue", getValue());
        }
    }

    public void setValue(float value) {
        if(voltageSource) {
            frequency = 0;
            amplitude = 0;
            voltageSourceNode.setVoltageProvider(null);
            voltageSourceNode.setVoltage(value);
        } else {
            currentSourceNode.setCurrent(value);
        }
        markDirty();
    }

    /** a command / computer can take over the value (upstream CC integration "overwrite") */
    public void setOverwrite(boolean overwrite) {
        this.overwrite = overwrite;
    }

    public void setValue(float amplitude, float frequency, float dc) {
        if(voltageSource) {
            this.frequency = frequency;
            this.amplitude = amplitude;
            this.dc = dc;
            voltageSourceNode.setVoltageProvider(this::sine);
        } else {
            throw new UnsupportedOperationException("Current source doesn't support frequency argument");
        }
        markDirty();
    }

    public float getValue() {
        if(voltageSource) {
            return (float) voltageSourceNode.getVoltage();
        } else {
            return (float) currentSourceNode.getCurrent();
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        Lang.translate("gui.creative_source.info_header").forGoggles(tooltip);
        Lang.builder().translate("gui.creative_source.voltage")
                .style(TextFormatting.GRAY)
                .forGoggles(tooltip);

        var voltage = (voltageSource ? voltageSourceNode.getPositive().getVoltage() - voltageSourceNode.getNegative().getVoltage() : currentSourceNode.getVoltage());
        Lang.builder()
                .text(String.format("%.2f", voltage))
                .text(" ")
                .add(Unit.VOLTAGE.get())
                .style(TextFormatting.BLUE)
                .forGoggles(tooltip, 1);

        Lang.builder().translate("gui.creative_source.current")
                .style(TextFormatting.GRAY)
                .forGoggles(tooltip);

        var current = (voltageSource ? -voltageSourceNode.getCurrent() : currentSourceNode.getCurrent());
        Lang.builder()
                .text(String.format("%.2f", current))
                .text(" ")
                .add(Unit.CURRENT.get())
                .style(TextFormatting.GREEN)
                .forGoggles(tooltip, 1);

        return true;
    }

    public boolean isCurrentSource() {
        return !voltageSource;
    }
}
