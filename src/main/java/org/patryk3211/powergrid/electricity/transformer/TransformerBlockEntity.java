/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.transformer;

import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagDouble;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.common.util.Constants;
import org.patryk3211.powergrid.base.IHaveGoggleInformation;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.IHelperTerminal;
import org.patryk3211.powergrid.electricity.base.ITerminalPlacement;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.TransformerCoupling;
import org.patryk3211.powergrid.electricity.sim.special.SplitTransformerControllerWire;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.Unit;

import javax.annotation.Nullable;
import java.util.List;

import static org.patryk3211.powergrid.electricity.sim.special.SplitTransformerControllerWire.AVG_SAMPLE_COUNT;

public abstract class TransformerBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation, IHelperTerminal {
    protected TransformerCoilParameters primaryCoil = new TransformerCoilParameters();
    protected TransformerCoilParameters secondaryCoil = new TransformerCoilParameters();

    protected ElectricWire primaryStray;
    protected ElectricWire mutualInductance;
    protected TransformerCoupling coupling;

    protected SplitTransformerControllerWire couplingI1;
    protected SplitTransformerControllerWire couplingI2;

    public float lastCurrent;

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.fromConfig(this);
    }

    public abstract double coreAl();
    public abstract double couplingFactor();

    /** the tile that holds the electric circuit (all of them except the medium transformer's other 3 parts) */
    public boolean isHolder() {
        return true;
    }

    @Override
    public void tick() {
        float power = 0;
        lastCurrent = 0;
        if(primaryStray != null && primaryStray.isConverged()) {
            var I1 = primaryStray.current();
            power += I1 * I1 * primaryStray.getResistance();
            lastCurrent += Math.abs(I1);
        }
        if(mutualInductance != null && mutualInductance.isConverged()) {
            var I3 = mutualInductance.current();
            power += I3 * I3 * mutualInductance.getResistance();
            lastCurrent += Math.abs(I3);
        }
        if(thermalBehaviour != null && !world.isRemote)
            thermalBehaviour.applyTickPower(power);
        super.tick();
    }

    @Override
    public void electricalTick() {
        if(couplingI1 != null && couplingI1.isConverged() && couplingI2.isConverged()) {
            markDirty();
        }
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        boolean rebuild = false;
        if(tag.hasKey("Primary")) {
            rebuild |= primaryCoil.readNbt(tag.getCompoundTag("Primary"));
        } else {
            rebuild |= primaryCoil.clear();
        }
        if(tag.hasKey("Secondary")) {
            rebuild |= secondaryCoil.readNbt(tag.getCompoundTag("Secondary"));
        } else {
            rebuild |= secondaryCoil.clear();
        }

        if(rebuild && electricBehaviour != null) {
            electricBehaviour.rebuildCircuit(false);
            tag.removeTag("Rebuild");
        }

        if(splittingTransformers() && couplingI1 != null && couplingI2 != null) {
            var avgData = tag.getTagList("TrAvgDat", Constants.NBT.TAG_DOUBLE);
            if(avgData.tagCount() == AVG_SAMPLE_COUNT * 2) {
                for(int i = 0; i < AVG_SAMPLE_COUNT; ++i) {
                    couplingI1.samples[i] = avgData.getDoubleAt(i * 2);
                    couplingI2.samples[i] = avgData.getDoubleAt(i * 2 + 1);
                }
                couplingI1.avgHead = tag.getInteger("PAvgHead");
                couplingI2.avgHead = tag.getInteger("SAvgHead");
            }
        }

        super.read(tag, clientPacket);
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        if(primaryCoil.isDefined()) {
            var primary = new NBTTagCompound();
            primaryCoil.writeNbt(primary);
            tag.setTag("Primary", primary);
        }
        if(secondaryCoil.isDefined()) {
            var secondary = new NBTTagCompound();
            secondaryCoil.writeNbt(secondary);
            tag.setTag("Secondary", secondary);
        }
        if(splittingTransformers() && couplingI1 != null && couplingI2 != null) {
            var avgData = new NBTTagList();
            for(int i = 0; i < AVG_SAMPLE_COUNT; ++i) {
                avgData.appendTag(new NBTTagDouble(couplingI1.samples[i]));
                avgData.appendTag(new NBTTagDouble(couplingI2.samples[i]));
            }
            tag.setTag("TrAvgDat", avgData);
            tag.setInteger("PAvgHead", couplingI1.avgHead);
            tag.setInteger("SAvgHead", couplingI2.avgHead);
        }
    }

    public boolean isTerminalUsed(int index) {
        if(primaryCoil.isDefined()) {
            if(primaryCoil.getTerminal1() == index || primaryCoil.getTerminal2() == index)
                return true;
        }
        if(secondaryCoil.isDefined()) {
            if(secondaryCoil.getTerminal1() == index || secondaryCoil.getTerminal2() == index)
                return true;
        }
        return false;
    }

    public void makePrimary(int terminal1, int terminal2, int turns, Item item) {
        primaryCoil.set(terminal1, terminal2, turns, item);
        coilsChanged();
    }

    public boolean hasPrimary() {
        return primaryCoil.isDefined();
    }

    public TransformerCoilParameters getPrimary() {
        return primaryCoil;
    }

    public void makeSecondary(int terminal1, int terminal2, int turns, Item item) {
        secondaryCoil.set(terminal1, terminal2, turns, item);
        coilsChanged();
    }

    public boolean hasSecondary() {
        return secondaryCoil.isDefined();
    }

    public TransformerCoilParameters getSecondary() {
        return secondaryCoil;
    }

    public void removeSecondary() {
        secondaryCoil.clear();
        coilsChanged();
    }

    public void removePrimary() {
        primaryCoil.clear();
        coilsChanged();
    }

    private void coilsChanged() {
        electricBehaviour.rebuildCircuit(false);
        if(world != null && !world.isRemote)
            updateCoilBlockState();
        notifyUpdate();
    }

    public void updateCoilBlockState() {
    }

    public static float mutualMultiplier() {
        return ModdedConfigs.server().electricity.transformerMutualInductanceMultiplier.getF();
    }

    public static boolean splittingTransformers() {
        return ModdedConfigs.server().electricity.solver.splittingTransformers.get();
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        coupling = null;
        couplingI1 = null;
        couplingI2 = null;
        primaryStray = null;
        mutualInductance = null;

        var coreAl = coreAl();
        var couplingFactor = couplingFactor();
        var primaryTurns = primaryCoil.getTurns();
        var secondaryTurns = secondaryCoil.getTurns();

        builder.setTerminalCount(4);

        double primaryInductance = primaryTurns * primaryTurns * coreAl;
        double secondaryInductance = secondaryTurns * secondaryTurns * coreAl;

        if(primaryCoil.isDefined() && secondaryCoil.isDefined()) {
            boolean flipped = primaryTurns > secondaryTurns;
            var primaryCoil = flipped ? this.secondaryCoil : this.primaryCoil;
            var secondaryCoil = flipped ? this.primaryCoil : this.secondaryCoil;
            if(flipped) {
                var b = primaryTurns;
                primaryTurns = secondaryTurns;
                secondaryTurns = b;

                var b2 = primaryInductance;
                primaryInductance = secondaryInductance;
                secondaryInductance = b2;
            }

            float ratio = (float) secondaryTurns / primaryTurns;
            double mutualInductance = couplingFactor * primaryInductance;

            float primaryStray = (float) (primaryInductance - mutualInductance);
            float secondaryStray = (float) (secondaryInductance - ratio * ratio * mutualInductance);

            var Tnode = builder.addInternalNode();

            var P1 = builder.terminalNode(primaryCoil.getTerminal1());
            var P2 = builder.terminalNode(primaryCoil.getTerminal2());

            this.primaryStray = builder.connect(primaryStray, P1, Tnode);
            this.mutualInductance = builder.connect((float) mutualInductance * mutualMultiplier(), Tnode, P2);
            if(primaryTurns == secondaryTurns && splittingTransformers()) {
                double sourceConductance = 1 / secondaryStray;
                double sinkConductance = 1 / mutualInductance;
                this.couplingI1 = new SplitTransformerControllerWire(P1, P2, sinkConductance, sourceConductance);
                this.couplingI2 = new SplitTransformerControllerWire(builder.terminalNode(secondaryCoil.getTerminal1()),
                        builder.terminalNode(secondaryCoil.getTerminal2()), sinkConductance, sourceConductance);
                this.couplingI1.secondary = this.couplingI2;
                this.couplingI2.secondary = this.couplingI1;
                builder.add(couplingI1);
                builder.add(couplingI2);
            } else {
                this.coupling = builder.couple(ratio, secondaryStray, Tnode, P2, builder.terminalNode(secondaryCoil.getTerminal1()), builder.terminalNode(secondaryCoil.getTerminal2()));
            }
        } else if(primaryCoil.isDefined()) {
            this.primaryStray = builder.connect((float) primaryInductance * mutualMultiplier(), builder.terminalNode(primaryCoil.getTerminal1()), builder.terminalNode(primaryCoil.getTerminal2()));
        } else if(secondaryCoil.isDefined()) {
            this.primaryStray = builder.connect((float) secondaryInductance * mutualMultiplier(), builder.terminalNode(secondaryCoil.getTerminal1()), builder.terminalNode(secondaryCoil.getTerminal2()));
        }
    }

    protected int connectedTerminalIndex(int index) {
        if(primaryCoil.isDefined()) {
            if(primaryCoil.getTerminal1() == index) {
                return primaryCoil.getTerminal2();
            } else if(primaryCoil.getTerminal2() == index) {
                return primaryCoil.getTerminal1();
            }
        }
        if(secondaryCoil.isDefined()) {
            if(secondaryCoil.getTerminal1() == index) {
                return secondaryCoil.getTerminal2();
            } else if(secondaryCoil.getTerminal2() == index) {
                return secondaryCoil.getTerminal1();
            }
        }
        return -1;
    }

    @Nullable
    @Override
    public ITerminalPlacement connectedTerminal(IBlockState state, int index) {
        if(!(state.getBlock() instanceof TransformerBlock block))
            return null;
        int outIndex = connectedTerminalIndex(index);
        if(outIndex >= 0)
            return block.terminal(state, outIndex);
        return null;
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        if(!isPlayerSneaking)
            return false;

        Lang.builder().translate("gui.transformer.info_header").forGoggles(tooltip);
        Lang.builder().translate("gui.transformer.ratio").style(TextFormatting.GRAY).forGoggles(tooltip);

        var primaryTurns = primaryCoil.getTurns();
        var secondaryTurns = secondaryCoil.getTurns();

        int largestCommonDenominator = 1;
        if(primaryTurns > 0 && secondaryTurns > 0) {
            for(int i = 2; i <= Math.max(primaryTurns, secondaryTurns); ++i) {
                if(primaryTurns % i == 0 && secondaryTurns % i == 0)
                    largestCommonDenominator = i;
            }
        }
        Lang.number(primaryTurns / largestCommonDenominator).text(":").add(Lang.number(secondaryTurns / largestCommonDenominator))
                .style(TextFormatting.AQUA).forGoggles(tooltip, 1);
        if(primaryStray != null && mutualInductance != null) {
            float primary = (float) primaryStray.getResistance();
            float secondary = coupling != null ? coupling.getResistance() : (float) couplingI1.getResistance();
            if(primaryTurns > secondaryTurns) {
                var r = primary;
                primary = secondary;
                secondary = r;
            }
            Lang.builder().translate("gui.transformer.primary_stray").style(TextFormatting.GRAY).forGoggles(tooltip);
            Unit.RESISTANCE.formatWithPrefixes(primary).style(TextFormatting.AQUA).forGoggles(tooltip, 1);
            Lang.builder().translate("gui.transformer.secondary_stray").style(TextFormatting.GRAY).forGoggles(tooltip);
            Unit.RESISTANCE.formatWithPrefixes(secondary).style(TextFormatting.AQUA).forGoggles(tooltip, 1);
            Lang.builder().translate("gui.transformer.parallel_resistance").style(TextFormatting.GRAY).forGoggles(tooltip);
            Unit.RESISTANCE.formatWithPrefixes(mutualInductance.getResistance()).style(TextFormatting.AQUA).forGoggles(tooltip, 1);
        } else if(primaryStray != null) {
            Lang.builder().translate("gui.transformer.parallel_resistance").style(TextFormatting.GRAY).forGoggles(tooltip);
            Unit.RESISTANCE.formatWithPrefixes(primaryStray.getResistance()).style(TextFormatting.AQUA).forGoggles(tooltip, 1);
        }
        return true;
    }
}
