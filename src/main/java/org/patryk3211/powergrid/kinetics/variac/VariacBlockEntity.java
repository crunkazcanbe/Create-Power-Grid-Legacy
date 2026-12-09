/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.variac;

import net.minecraft.util.text.TextFormatting;
import org.patryk3211.powergrid.base.IHaveGoggleInformation;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.TransformerCoupling;
import org.patryk3211.powergrid.kinetics.base.TunedBlockEntity;
import org.patryk3211.powergrid.utility.Lang;

import javax.annotation.Nullable;
import java.util.List;

/** Variable autotransformer: the shaft moves the tap, secondary = ratio x primary (1% .. 100%). */
public class VariacBlockEntity extends TunedBlockEntity implements IHaveGoggleInformation {
    public static final float PRIMARY_TURNS = 25;
    public static final float CORE_AL = 1.5f;
    public static final float COUPLING_FACTOR = 0.9999f;
    public static final float PRIMARY_INDUCTANCE = PRIMARY_TURNS * PRIMARY_TURNS * CORE_AL;

    protected ElectricWire primaryStray;
    protected ElectricWire mutualInductance;
    protected TransformerCoupling coupling;

    public float lastCurrent;

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.fromConfig(this);
    }

    public float getRatio() {
        if(arm == null)
            return 0.01f;
        return arm.getValue() * 0.99f + 0.01f;
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(3);

        var secondaryTurns = getRatio() * PRIMARY_TURNS;
        float secondaryInductance = secondaryTurns * secondaryTurns * CORE_AL;
        float mutualInductance = secondaryInductance * COUPLING_FACTOR;
        float ratio = getRatio();
        float primaryStray = PRIMARY_INDUCTANCE - mutualInductance;
        float secondaryStray = secondaryInductance - ratio * ratio * mutualInductance;

        var Tnode = builder.addInternalNode();
        this.primaryStray = builder.connect(primaryStray, builder.terminalNode(0), Tnode);
        this.mutualInductance = builder.connect(mutualInductance, Tnode, builder.terminalNode(1));
        this.coupling = builder.couple(ratio, secondaryStray * ratio * ratio, Tnode, builder.terminalNode(1),
                builder.terminalNode(2), builder.terminalNode(1));
    }

    @Override
    public void refreshParameters() {
        if(primaryStray == null)
            return;
        var secondaryTurns = getRatio() * PRIMARY_TURNS;
        float secondaryInductance = secondaryTurns * secondaryTurns * CORE_AL;
        float ratio = getRatio();
        float mutualInductance = secondaryInductance / (ratio * ratio) * COUPLING_FACTOR;
        float primaryStray = PRIMARY_INDUCTANCE - mutualInductance;
        float secondaryStray = secondaryInductance - ratio * ratio * mutualInductance;
        this.primaryStray.setResistance(primaryStray);
        this.mutualInductance.setResistance(mutualInductance * ModdedConfigs.server().electricity.transformerMutualInductanceMultiplier.getF());
        this.coupling.setRatio(ratio);
        this.coupling.setResistance(secondaryStray * ratio * ratio);
    }

    @Override
    public void tick() {
        float power = 0;
        lastCurrent = 0;
        if(primaryStray != null && primaryStray.isConverged()) {
            var I1 = primaryStray.current();
            power += (float) (I1 * I1 * primaryStray.getResistance());
            lastCurrent += Math.abs(I1);
        }
        if(mutualInductance != null && mutualInductance.isConverged()) {
            var I3 = mutualInductance.current();
            power += (float) (I3 * I3 * mutualInductance.getResistance());
            lastCurrent += Math.abs(I3);
        }
        if(thermalBehaviour != null && !world.isRemote)
            thermalBehaviour.applyTickPower(power);
        super.tick();
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        if(!isPlayerSneaking)
            return false;
        Lang.builder().translate("gui.transformer.info_header").forGoggles(tooltip);
        Lang.builder().translate("gui.transformer.ratio").style(TextFormatting.GRAY).forGoggles(tooltip);
        Lang.number(1 / getRatio()).text(":1").style(TextFormatting.AQUA).forGoggles(tooltip, 1);
        return true;
    }
}
