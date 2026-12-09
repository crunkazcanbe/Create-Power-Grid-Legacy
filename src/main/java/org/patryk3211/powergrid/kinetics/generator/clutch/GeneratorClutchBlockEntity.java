/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.generator.clutch;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.IHaveGoggleInformation;
import org.patryk3211.powergrid.base.ScrollValueBehaviour;
import org.patryk3211.powergrid.base.SmartKineticBlockEntity;
import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.kinetics.generator.IRotorAssemblyPart;
import org.patryk3211.powergrid.kinetics.generator.rotor.RotorBehaviour;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.Mth;
import org.patryk3211.powergrid.utility.NumberFormats;

import java.util.List;

import static org.patryk3211.powergrid.kinetics.base.KineticsUtil.maxRPM;
import static org.patryk3211.powergrid.kinetics.base.KineticsUtil.torqueForStress;

public class GeneratorClutchBlockEntity extends SmartKineticBlockEntity implements RotorBehaviour.IForceSource, IHaveGoggleInformation, nl.melonstudios.create.tileentity.IDisplaySource {
    public static final int GENERATOR = 0, MOTOR = 1;

    protected RotorBehaviour rotorBehaviour;
    private ScrollValueBehaviour mode;
    private int currentRedstonePower;
    public float load;
    private float motorLoad;
    private boolean recalculateStress = false;
    private int generatedSpeed;
    private int prevRedstoneOut;

    public GeneratorClutchBlockEntity() {
        setTickRateLazy(10);
    }

    private int mode() {
        return mode == null ? GENERATOR : mode.getValue();
    }

    public void changeMode() {
        if(world == null || world.isRemote) return;
        if(!ticked) {
            // loading (ScrollValueBehaviour#initialize replays the value): the tile is not in its kinetic network yet. Removing
            // and re-adding it here made Create Legacy+ count its stress twice (KineticNetwork#addSilently skips members that
            // are already in), so every save/reload left the clutch's stress behind as phantom "unloaded" stress.
            recalculateStress = true;
            return;
        }
        if(hasNetwork()) {
            var network = getOrCreateNetwork();
            network.remove(this);
            if(mode() == GENERATOR)
                generatedSpeed = 0;
            network.add(this);
        }
        recalculateStress = true;
        updateGeneratedRotation();
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        rotorBehaviour = new RotorBehaviour(this, ((IRotorAssemblyPart) getBlockType()).getInertia(), 0);
        rotorBehaviour.forceSource(this);
        rotorBehaviour.setChangeCallback(() -> recalculateStress = true);
        behaviours.add(rotorBehaviour);
        mode = new ScrollValueBehaviour(Lang.translateDirect("gui.clutch_mode"), this);
        mode.between(GENERATOR, MOTOR);
        mode.withFormatter(i -> Lang.translate(i == MOTOR ? "gui.clutch_mode.motor" : "gui.clutch_mode.generator").string());
        mode.onFace((be, dir) -> getBlockState() == null || getBlockState().getValue(GeneratorClutchBlock.FACING).getAxis() != dir.getAxis());
        mode.withCallback(i -> changeMode());
        behaviours.add(mode);
    }

    @Override
    public float sourceForce(float velocity) {
        if(mode() == MOTOR)
            return 0;
        if(getTheoreticalSpeed() == 0 || overstressed)
            return 0;
        return (float) (torqueForStress() * lastStressApplied / 30 * Math.PI);
    }

    @Override
    public float forceSpeed() {
        return getTheoreticalSpeed();
    }

    @Override
    public void receiveUsedForce(float percent) {
        load = percent;
    }

    public void updateStrength(int receivedRedstonePower) {
        if(currentRedstonePower != receivedRedstonePower) {
            currentRedstonePower = receivedRedstonePower;
            recalculateStress = true;
        }
    }

    @Override
    public float getGeneratedSpeed() {
        return generatedSpeed;
    }

    @Override
    public void tickLazy() {
        super.tickLazy();
        if(world != null && mode() == MOTOR && !world.isRemote && rotorBehaviour != null) {
            var newSpeed = (int) rotorBehaviour.getAngularVelocity();
            if(newSpeed > maxRPM()) newSpeed = maxRPM();
            if(newSpeed < -maxRPM()) newSpeed = -maxRPM();
            if(newSpeed != generatedSpeed) {
                generatedSpeed = newSpeed;
                updateGeneratedRotation();
            }
        }
    }

    @Override
    public void updateFromNetwork(float maxStress, float currentStress, int networkSize) {
        super.updateFromNetwork(maxStress, currentStress, networkSize);
        motorLoad = maxStress == 0 ? 0 : currentStress / maxStress;
    }

    public int getRedstoneOutput() {
        float load = getLoad();
        return Mth.floor(load * 14.0f) + (load > 0.001 ? 1 : 0);
    }

    public float getLoad() {
        return mode() == MOTOR ? motorLoad : load;
    }

    @Override
    public void tick() {
        super.tick();
        if(world == null || rotorBehaviour == null) return;
        if(recalculateStress) {
            if(hasNetwork() && !world.isRemote) {
                var network = getOrCreateNetwork();
                network.updateImpactFor(this, calculateImpact());
                network.updateCapacityFor(this, calculateCapacity());
                sync();
            }
            recalculateStress = false;
        }
        if(mode() == MOTOR) {
            var force = (float) (torqueForStress() * Mth.clamp(motorLoad, 0, 1) * lastCapacityProvided / 30 * Math.PI);
            var maxForce = rotorBehaviour.getAngularVelocity() * rotorBehaviour.getInertia() * 20f;
            if(force > Math.abs(maxForce))
                force = Math.abs(maxForce);
            rotorBehaviour.applyTickForce(-force * Math.signum(rotorBehaviour.getAngularVelocity()));
        }
        if(!world.isRemote && getRedstoneOutput() != prevRedstoneOut) {
            world.updateComparatorOutputLevel(pos, getBlockType());
            prevRedstoneOut = getRedstoneOutput();
        }
    }

    @Override
    protected void write(NBTTagCompound compound, boolean clientPacket) {
        super.write(compound, clientPacket);
        compound.setByte("Power", (byte) currentRedstonePower);
        if(generatedSpeed != 0)
            compound.setInteger("GeneratedSpeed", generatedSpeed);
        if(clientPacket && mode() == MOTOR)
            compound.setFloat("MotorLoad", motorLoad);
    }

    @Override
    protected void read(NBTTagCompound compound, boolean clientPacket) {
        super.read(compound, clientPacket);
        currentRedstonePower = compound.getByte("Power");
        generatedSpeed = compound.hasKey("GeneratedSpeed") ? compound.getInteger("GeneratedSpeed") : 0;
        if(clientPacket && mode() == MOTOR)
            motorLoad = compound.getFloat("MotorLoad");
    }

    public float stressSum() {
        float[] total = {0};
        rotorBehaviour.forEachSegment(segment -> total[0] += BlockValues.impact(segment.getBlockState().getBlock()));
        return total[0];
    }

    @Override
    public float calculateImpact() {
        // client (goggles): the server's value comes with the tile sync; the client's own view of the rotor segments can
        // be partial after a reload, which showed a wrong impact
        if(world != null && world.isRemote && !isVirtual())
            return lastStressApplied;
        if(rotorBehaviour != null && mode() == GENERATOR) {
            float couplingStrength = (15 - currentRedstonePower) / 15f;
            return lastStressApplied = stressSum() * couplingStrength;
        }
        return lastStressApplied = 0;
    }

    @Override
    public float calculateCapacity() {
        if(world != null && world.isRemote && !isVirtual())
            return lastCapacityProvided;
        if(rotorBehaviour != null && mode() == MOTOR) {
            float couplingStrength = (15 - currentRedstonePower) / 15f;
            return lastCapacityProvided = stressSum() * couplingStrength;
        }
        return lastCapacityProvided = 0;
    }

    public float getRotorSpeed() {
        return rotorBehaviour == null ? 0 : rotorBehaviour.getAngularVelocity();
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        Lang.translate("gui.clutch_mode").text(": ").add(Lang.translate(mode() == MOTOR ? "gui.clutch_mode.motor" : "gui.clutch_mode.generator")).forGoggles(tooltip);
        Lang.text("Rotor: " + NumberFormats.formatPrecise(getRotorSpeed()) + " RPM").style(net.minecraft.util.text.TextFormatting.AQUA).forGoggles(tooltip, 1);
        Lang.text("Load: " + Math.round(getLoad() * 100) + "%").style(net.minecraft.util.text.TextFormatting.GRAY).forGoggles(tooltip, 1);
        if(isPlayerSneaking && rotorBehaviour != null)
            Lang.text("Rotor parts: " + rotorBehaviour.getSegmentCount()).style(net.minecraft.util.text.TextFormatting.DARK_GRAY).forGoggles(tooltip, 1);
        return true;
    }

    public EnumFacing facing() {
        var s = getBlockState();
        return s == null ? EnumFacing.NORTH : s.getValue(GeneratorClutchBlock.FACING);
    }

    /** Display Link source (upstream ClutchDisplaySource): name | load % and rotor RPM */
    @Override
    public String displayText() {
        return getBlockType().getLocalizedName() + "|" + Math.round(getLoad() * 100) + "% " + NumberFormats.formatConstant(Math.abs(getRotorSpeed())) + " RPM";
    }
}
