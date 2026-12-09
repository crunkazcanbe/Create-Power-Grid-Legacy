/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.carbonpile;

import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.TextFormatting;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.IHaveGoggleInformation;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.Mth;
import org.patryk3211.powergrid.utility.NumberFormats;
import org.patryk3211.powergrid.utility.Unit;

import javax.annotation.Nullable;
import java.util.List;

public class CarbonPileCoilBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation, ElectricBehaviour.SyncAppender {
    private ElectricWire coil;
    private SwitchedWire pile;
    private float baseResistance;
    private float trim = 1;
    private float coilPull = 0;

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.fromConfig(this);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        electricBehaviour.setSyncAppender(this);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(4);
        coil = builder.connect(resistance(), builder.terminalNode(0), builder.terminalNode(1));
        // Resistance values won't be valid here
        pile = builder.connectSwitch(1, builder.terminalNode(2), builder.terminalNode(3), false);
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        baseResistance = tag.getFloat("Base");
        trim = tag.hasKey("Trim") ? tag.getFloat("Trim") : 1;
        coilPull = tag.getFloat("Coil");
        refreshResistance();
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.setFloat("Base", baseResistance);
        tag.setFloat("Trim", trim);
        tag.setFloat("Coil", coilPull);
    }

    public static float gain() {
        return ModdedConfigs.server().electricity.carbonPileGain.getF();
    }

    public void refreshResistance() {
        // placed by hand: onBlockAdded -> pileChanged runs before the behaviours (and so the circuit) exist
        if(pile == null)
            return;
        var R = baseResistance * trim * (1 + Math.sqrt(coilPull * coilPull * coilPull) * gain());
        pile.setState(R > 0);
        if(R > 0) {
            // Max coil current makes the resistance twice as high
            pile.setResistance(R);
        }
    }

    public void pileChanged() {
        baseResistance = 0;
        var p = pos.up();
        IBlockState state;
        while((state = world.getBlockState(p)).getBlock() instanceof CarbonPileBlock) {
            baseResistance += BlockValues.resistance(state.getBlock());
            p = p.up();
        }
        if(baseResistance == 0 && pile != null) {
            pile.setState(false);
        }
        trim = 1.0f;
        refreshResistance();
        notifyUpdate();
    }

    @Override
    public void electricalTick() {
        applyPower(coil);
        if(coil.isConverged()) {
            coilPull = (float) (Mth.clamp(Math.abs(coil.current()) * 5, 0, 2) * 0.5 + coilPull * 0.5);
            refreshResistance();
            markDirty();
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        if(pile == null || !pile.getState())
            return false;
        Lang.translate("gui.carbon_pile.info_header").forGoggles(tooltip);
        Lang.translate("gui.carbon_pile.min_resistance").style(TextFormatting.GRAY).forGoggles(tooltip);
        Lang.text(NumberFormats.formatConstant(baseResistance * trim)).text(" ").add(Unit.RESISTANCE.get()).style(TextFormatting.AQUA).forGoggles(tooltip, 1);
        Lang.translate("gui.carbon_pile.current_resistance").style(TextFormatting.GRAY).forGoggles(tooltip);
        Lang.text(NumberFormats.formatConstant(pile.getResistance())).text(" ").add(Unit.RESISTANCE.get()).style(TextFormatting.AQUA).forGoggles(tooltip, 1);
        return true;
    }

    public float getTrim() {
        return trim;
    }

    public void setTrim(float trim) {
        this.trim = trim;
        refreshResistance();
        notifyUpdate();
    }

    public AbstractElectricWire getPileWire() {
        return pile;
    }

    @Nullable
    private CarbonPileBlockEntity top() {
        var p = pos.up();
        IBlockState state;
        while((state = world.getBlockState(p)).getBlock() instanceof CarbonPileBlock) {
            if(state.getValue(CarbonPileBlock.TOP))
                return world.getTileEntity(p) instanceof CarbonPileBlockEntity be ? be : null;
            p = p.up();
        }
        return null;
    }

    @Override
    public void writeToSync(PacketBuffer buffer) {
        // Synchronized only for the goggle information (+ the pile's temperature for its smoke).
        buffer.writeFloat((float) pile.getResistance());
        var be = top();
        buffer.writeFloat(be != null && be.thermal != null ? be.thermal.getTemperature() : -1000);
    }

    @Override
    public void readFromSync(PacketBuffer buffer) {
        pile.setResistance(Math.max(1e-6, buffer.readFloat()));
        float t = buffer.readFloat();
        var be = top();
        if(be != null && be.thermal != null && t > -999)
            be.thermal.setTemperature(t);
    }
}
