/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.battery;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.TextFormatting;
import org.patryk3211.powergrid.base.IHaveGoggleInformation;
import net.minecraft.util.math.BlockPos;
import nl.melonstudios.create.tileentity.IDisplaySource;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ProxyElectricBehaviour;
import org.patryk3211.powergrid.utility.BlockGroups;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.node.VoltageSourceCoupling;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.NumberFormats;
import org.patryk3211.powergrid.utility.Unit;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Battery. Touching lead-acid battery blocks form one multiblock battery (upstream MultiBlockBatteryEntity, max 3x3x5 = 45
 * blocks): the lowest block owns the voltage source (charge = all blocks' charge, internal resistance / block count) and
 * every block's connector / cord leads to it. 1.12 port: any touching shape (not only cuboids) and each block keeps its own
 * share of the charge, so breaking a block takes exactly its share with it.
 */
public class BatteryBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation, IDisplaySource {
    public static final int MAX_GROUP = 45;
    protected VoltageSourceCoupling sourceCoupling;

    protected BatterySpec spec;
    protected double capacity;
    protected double energy = -1;

    @Nullable private BlockPos ownerPos;
    private List<BlockPos> members = java.util.Collections.emptyList();
    private boolean regroup = true;

    public BatteryBlockEntity() {
        setTickRateLazy(20);
    }

    @Override
    public boolean isNoisy() {
        return false;
    }

    protected BatterySpec spec() {
        if(spec == null) {
            var s = getBlockState();
            spec = s != null && s.getBlock() instanceof AbstractBatteryBlock b ? b.getSpec() : SimpleBatterySpec.ACID_BATTERY;
            capacity = spec.getMaxCharge();
            if(energy < 0)
                energy = spec.getInitialCharge();
        }
        return spec;
    }

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.fromConfig(this);
    }

    public void updateParameters() {
        if(sourceCoupling == null || !isOwner())
            return;
        double e = groupEnergy();
        if(e <= 0)
            return;
        float chargeLevel = (float) (e / groupCapacity());
        sourceCoupling.setVoltage(spec().calculateVoltage(chargeLevel));
        sourceCoupling.setResistance(spec().calculateResistance(chargeLevel) / groupSize());
    }

    // ------------------------------------------------------------------ multiblock
    protected boolean merges() {
        return getBlockType() instanceof BatteryBlock;
    }

    @Override
    public ElectricBehaviour specifyElectricBehaviour() {
        return merges() ? new ProxyElectricBehaviour(this, this::effectiveOwner) : super.specifyElectricBehaviour();
    }

    @Nullable
    private BlockPos effectiveOwner() {
        return ownerPos == null || ownerPos.equals(pos) ? null : ownerPos;
    }

    public boolean isOwner() {
        return effectiveOwner() == null;
    }

    public int groupSize() {
        return isOwner() ? Math.max(members.size(), 1) : ownerTE() == null ? 1 : ownerTE().groupSize();
    }

    @Nullable
    public BatteryBlockEntity ownerTE() {
        if(isOwner()) return this;
        if(world == null || !world.isBlockLoaded(ownerPos, false)) return null;
        var te = world.getTileEntity(ownerPos);
        return te instanceof BatteryBlockEntity b ? b : null;
    }

    private List<BatteryBlockEntity> memberTEs() {
        List<BatteryBlockEntity> l = new java.util.ArrayList<>();
        if(members.isEmpty()) { l.add(this); return l; }
        for(var p : members) {
            var te = p.equals(pos) ? this : world.getTileEntity(p);
            if(te instanceof BatteryBlockEntity b) l.add(b);
        }
        return l;
    }

    /** charge of the whole multiblock (J) */
    public double groupEnergy() {
        var o = ownerTE();
        if(o == null) return getEnergy();
        double e = 0;
        for(var b : o.memberTEs()) e += Math.max(b.getEnergy(), 0);
        return e;
    }

    public double groupCapacity() {
        return getCapacity() * groupSize();
    }

    private void recomputeGroup() {
        regroup = false;
        if(world == null || !merges()) return;
        var group = BlockGroups.connected(world, pos, getBlockType(), MAX_GROUP);
        BlockPos owner = group == null ? pos : group.get(0);
        List<BlockPos> m = group == null || !owner.equals(pos) ? java.util.Collections.emptyList() : group;
        boolean changed = !owner.equals(ownerPos) || m.size() != members.size();
        ownerPos = owner;
        members = m;
        if(changed) {
            if(electricBehaviour instanceof ProxyElectricBehaviour proxy) proxy.targetChanged();
            updateParameters();
            if(!world.isRemote) { markDirty(); sendData(); }
        }
    }

    public void onNeighborChanged() {
        regroup = true;
    }

    @Override
    public void initialize() {
        recomputeGroup();
        super.initialize();
    }

    @Override
    public void initializeClient() {
        recomputeGroup();
        super.initializeClient();
    }

    @Override
    public void tick() {
        if(regroup && world != null) recomputeGroup();
        super.tick();
    }

    /**
     * Calculate power draw from the battery
     * @return Positive power draws energy, negative power recharges
     */
    public float calculatePower() {
        return (float) (-sourceCoupling.getCurrent() * sourceCoupling.getVoltage());
    }

    @Override
    public void electricalTick() {
        if(sourceCoupling == null)
            return;
        // Internal resistive losses
        var I = sourceCoupling.getCurrent();
        if(thermalBehaviour != null && sourceCoupling.isConverged())
            thermalBehaviour.applyTickPower(I * I * sourceCoupling.getResistance());

        // Extracted energy
        var power = calculatePower();
        if(!isOwner()) return;
        var cells = memberTEs();
        double share = power * 0.05f / cells.size();
        for(var b : cells) {
            b.spec();
            b.energy = Math.min(Math.max(b.energy - share, 0), b.capacity);
            b.markDirty();
        }
        if(groupEnergy() <= 0) {
            // If a battery reaches zero volts it is probably dead.
            sourceCoupling.setVoltage(0);
            return;
        }
        updateParameters();
    }

    @Override
    public void tickLazy() {
        super.tickLazy();
        if(world != null) {
            recomputeGroup();
            if(!world.isRemote) sendData();
        }
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.setDouble("Energy", energy);
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        if(tag.hasKey("Energy"))
            energy = tag.getDouble("Energy");
        updateParameters();
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        spec();
        builder.setTerminalCount(2);
        sourceCoupling = new VoltageSourceCoupling(builder.terminalNode(0), builder.terminalNode(1), 0.5f);
        builder.add(sourceCoupling);
        updateParameters();
    }

    public void setEnergy(double energy) {
        spec();
        this.energy = energy;
        updateParameters();
        if(world != null && !world.isRemote)
            notifyUpdate();
    }

    public boolean dropsCharge() {
        return true;
    }

    public double getCapacity() {
        spec();
        return capacity;
    }

    public double getEnergy() {
        spec();
        return energy;
    }

    /** charge in percent of the whole multiblock */
    public double chargePercent() {
        return groupEnergy() / groupCapacity() * 100;
    }

    /** Display Link source (upstream BatteryDisplaySource "value" mode): name | charge % */
    @Override
    public String displayText() {
        return getBlockType().getLocalizedName() + "|" + NumberFormats.formatConstant(chargePercent()) + "%";
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        Lang.translate("gui.battery.info_header").forGoggles(tooltip);
        if(groupSize() > 1)
            Lang.text("Multiblock: " + groupSize() + " cells").style(TextFormatting.DARK_GRAY).forGoggles(tooltip, 1);
        Lang.translate("tooltip.charge.current").style(TextFormatting.GRAY).forGoggles(tooltip);
        Lang.text(NumberFormats.formatConstant(chargePercent()) + "%").style(TextFormatting.AQUA).forGoggles(tooltip, 1);
        var sourceCoupling = ownerTE() == null ? null : ownerTE().sourceCoupling;
        if(sourceCoupling != null) {
            Lang.translate("gui.battery.voltage").style(TextFormatting.GRAY).forGoggles(tooltip);
            Lang.text(NumberFormats.formatPrecise(sourceCoupling.getVoltage()) + " ").add(Unit.VOLTAGE.get()).style(TextFormatting.BLUE).forGoggles(tooltip, 1);
            Lang.translate("gui.battery.current").style(TextFormatting.GRAY).forGoggles(tooltip);
            Lang.text(NumberFormats.formatPrecise(-sourceCoupling.getCurrent()) + " ").add(Unit.CURRENT.get()).style(TextFormatting.GREEN).forGoggles(tooltip, 1);
        }
        return true;
    }
}
