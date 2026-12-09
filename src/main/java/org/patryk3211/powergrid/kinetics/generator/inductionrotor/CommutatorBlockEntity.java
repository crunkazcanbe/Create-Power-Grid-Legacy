/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.generator.inductionrotor;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.IHaveGoggleInformation;
import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.IElectricEntity;
import org.patryk3211.powergrid.electricity.base.ProxyElectricBehaviour;
import org.patryk3211.powergrid.electricity.sim.calculation.Precalculated;
import org.patryk3211.powergrid.electricity.sim.calculation.PrecalculatedN;
import org.patryk3211.powergrid.electricity.sim.special.GeneratorCoupling;
import org.patryk3211.powergrid.kinetics.generator.rotor.RotorBlockEntity;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.NumberFormats;
import org.patryk3211.powergrid.utility.Unit;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.List;

/**
 * Commutator: holds the generator coupling of the whole rotor assembly: V = field * omega (field = sum of the induction
 * rotors' fields), series resistance = sum of the induction rotors' resistances, current through it brakes (generator) or
 * drives (motor) the rotor. A second commutator on the same assembly proxies its terminals to the first one.
 */
public class CommutatorBlockEntity extends RotorBlockEntity implements IElectricEntity, IHaveGoggleInformation {
    protected ProxyElectricBehaviour electricBehaviour;
    protected GeneratorCoupling source;
    private float resistance;
    private boolean updateBehaviour = true;
    private float emf;
    @Nullable private BlockPos mainPos;

    @SuppressWarnings({"unchecked", "rawtypes"})
    private final PrecalculatedN<Float, Precalculated<Float>> totalFieldStrength = new PrecalculatedN<>(CommutatorBlockEntity::fieldSum, 0.0f);

    private static void fieldSum(Precalculated<Float>[] rotors, Precalculated<Float>.ValueHandler valueHandler) {
        float totalField = 0;
        for(var rotor : rotors)
            totalField += rotor.get();
        valueHandler.emit(totalField);
    }

    @Override
    protected float damageRadius() {
        return 0;
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        if(resistance == 0)
            resistance = 1e-6f;
        source = builder.addInternalNode(GeneratorCoupling.class, builder.terminalNode(0), builder.terminalNode(1), resistance, rotorBehaviour);
        source.setFieldStrengthProvider(totalFieldStrength);
        source.setEmfValue(emf);
        emf = 0;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        rotorBehaviour.setChangeCallback(() -> updateBehaviour = true);
        electricBehaviour = new ProxyElectricBehaviour(this, () -> mainPos);
        electricBehaviour.setSyncAppender(rotorBehaviour);
        behaviours.add(electricBehaviour);
    }

    @Nullable
    public GeneratorCoupling getAssemblySource() {
        if(electricBehaviour != null && electricBehaviour.isProxying()) {
            var main = electricBehaviour.getMainBehaviour();
            if(main.isPresent() && main.get().blockEntity instanceof CommutatorBlockEntity c)
                return c.source;
            return null;
        }
        return source;
    }

    public float getCurrent() {
        var source = getAssemblySource();
        return source == null ? 0 : (float) -source.getCurrent();
    }

    public float getVoltage() {
        var source = getAssemblySource();
        return source == null ? 0 : (float) source.getVoltage();
    }

    public float getPower() {
        var source = getAssemblySource();
        return source == null ? 0 : (float) (-source.getCurrent() * source.getVoltage());
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        resistance = tag.getFloat("Resistance");
        if(source != null) {
            source.setEmfValue(tag.getFloat("EmfState"));
            source.setResistance(Math.max(resistance, 1e-6f));
        } else {
            emf = tag.getFloat("EmfState");
        }
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        if(source != null) {
            tag.setFloat("EmfState", (float) source.getEmfValue());
            tag.setFloat("Resistance", resistance);
        }
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void tick() {
        super.tick();
        if(updateBehaviour && world != null) {
            var rotors = new HashSet<Precalculated<Float>>();
            float r = 0;
            BlockPos main = null;
            for(var seg : collectSegments()) {
                if(seg instanceof InductionRotorBlockEntity rotor) {
                    r += BlockValues.resistance(rotor.getBlockType());
                    rotors.add(rotor.totalField);
                } else if(seg instanceof CommutatorBlockEntity c) {
                    if(main == null || c.pos.toLong() < main.toLong()) main = c.pos;
                }
            }
            resistance = r;
            var newMain = main == null || main.equals(pos) ? null : main;
            boolean mainChanged = !java.util.Objects.equals(newMain, mainPos);
            mainPos = newMain;
            if(source != null)
                source.setResistance(Math.max(resistance, 1e-6f));
            totalFieldStrength.updateDependency(rotors.toArray(new Precalculated[0]));
            if(mainChanged)
                electricBehaviour.targetChanged();
            updateBehaviour = false;
            markDirty();
        }
        if(world.isRemote) {
            var angular = rotorBehaviour.getAngularVelocityRadians();
            var current = getCurrent();
            // Max 5 particles per tick
            float chance = Math.min(Math.abs(angular / 32f * current / 4f), 5);
            if(!(getBlockType() instanceof CommutatorBlock brushes))
                return;
            var r = world.rand;
            var state = world.getBlockState(pos);
            while(chance > 0) {
                if(r.nextFloat() < chance) {
                    boolean secondBrush = r.nextBoolean();
                    var off = brushes.brushOffset(state);
                    double cx = pos.getX() + 0.5, cy = pos.getY() + 0.5, cz = pos.getZ() + 0.5;
                    double sx = secondBrush ? off.x : -off.x, sy = secondBrush ? off.y : -off.y, sz = secondBrush ? off.z : -off.z;
                    int velocityDir = (angular < 0 ^ secondBrush) ? 1 : -1;
                    var v = brushes.sparkVelocity(state, angular);
                    world.spawnParticle(EnumParticleTypes.FIREWORKS_SPARK, cx + sx + (r.nextFloat() - .5) / 16, cy + sy, cz + sz + (r.nextFloat() - .5) / 16,
                            v.x * velocityDir * 0.3, v.y * velocityDir * 0.3, v.z * velocityDir * 0.3);
                }
                chance -= 1;
            }
        }
    }

    private List<Object> collectSegments() {
        List<Object> l = new java.util.ArrayList<>();
        rotorBehaviour.forEachSegment(seg -> l.add(seg.blockEntity));
        return l;
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        Lang.translate("gui.generator.info_header").forGoggles(tooltip);
        Lang.text(NumberFormats.formatPrecise(rotorBehaviour.getAngularVelocity()) + " RPM").style(net.minecraft.util.text.TextFormatting.AQUA).forGoggles(tooltip, 1);
        Lang.text(NumberFormats.formatPrecise(getVoltage()) + " ").add(Unit.VOLTAGE.get()).style(net.minecraft.util.text.TextFormatting.BLUE).forGoggles(tooltip, 1);
        Lang.text(NumberFormats.formatPrecise(getCurrent()) + " ").add(Unit.CURRENT.get()).style(net.minecraft.util.text.TextFormatting.GREEN).forGoggles(tooltip, 1);
        Lang.text(NumberFormats.formatPrecise(getPower()) + " ").add(Unit.POWER.get()).style(net.minecraft.util.text.TextFormatting.YELLOW).forGoggles(tooltip, 1);
        return true;
    }

    public ElectricBehaviour getElectricBehaviour() {
        behaviours();
        return electricBehaviour;
    }
}
