/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.solarpanel;

import com.melonstudios.melonlib.network.TrackedByteBuf;
import io.netty.buffer.ByteBuf;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextFormatting;
import nl.melonstudios.create.tileentity.actor.TileEntityBearing;
import org.patryk3211.powergrid.base.*;
import org.patryk3211.powergrid.electricity.base.DirectionalElectricBlock;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.IElectricEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.CurrentSourceWire;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.NumberFormats;

import java.io.IOException;
import java.util.List;

import static org.patryk3211.powergrid.electricity.solarpanel.SolarHelper.*;

/**
 * Solar Panel Bearing (upstream SolarPanelBearingBlockEntity): Create Legacy+'s bearing (contraption, rotation) plus the
 * solar physics of the panels it carries: the panel normal turns with the bearing angle, the panels are in series
 * (current source + RS x panels), sun / weather / shade like a single solar panel.
 */
public class SolarPanelBearingBlockEntity extends TileEntityBearing implements ISmartTile, IElectricEntity, IHaveGoggleInformation {
    private final SmartTileHelper smart = new SmartTileHelper(this, this::addBehaviours, this::read);
    protected ElectricBehaviour electricBehaviour;
    protected CurrentSourceWire currentSource;
    protected ElectricWire seriesResistor;
    private int panels;
    private Vec3d localNormal;
    private float ambientTemp = -2000f, sunVisibility = 1;
    private int rayCastDelay;
    private boolean skyVisible = true;
    private double irradiance;

    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        electricBehaviour = new ElectricBehaviour(this);
        behaviours.add(electricBehaviour);
    }

    @Override public BehaviourHolder behaviours() { return smart.holder(); }
    @Override public void sendData() { sync(); }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        var node = builder.addInternalNode();
        currentSource = new CurrentSourceWire(node, builder.terminalNode(1), 0.00001f);
        seriesResistor = builder.connect(1f, node, builder.terminalNode(0));
        builder.add(currentSource);
    }

    @Override public void initialize() { behaviours().initialize(); super.initialize(); }
    @Override public void initializeClient() { behaviours().initialize(); super.initializeClient(); }

    @Override
    public void tick() {
        super.tick();
        behaviours().tick();
        if(!world.isRemote) electricalTick();
    }

    @Override
    public void tickLazy() {
        super.tickLazy();
        behaviours().lazyTick();
    }

    @Override
    public void onChunkUnload() {
        super.onChunkUnload();
        if(smart.created()) behaviours().unload();
    }

    @Override
    public void remove() {
        super.remove();
        if(smart.created()) behaviours().remove();
    }

    /** count the panels on the contraption and their (local) facing when it assembles */
    private void scanContraption() {
        panels = 0;
        localNormal = null;
        var e = attachedContraptionEntity;
        if(e == null || e.contraption == null) return;
        for(IBlockState s : e.contraption.blocks.values()) {
            if(!(s.getBlock() instanceof SolarPanelBlock)) continue;
            panels++;
            if(localNormal == null) {
                var f = s.getValue(DirectionalElectricBlock.FACING).getOpposite();
                localNormal = new Vec3d(f.getXOffset(), f.getYOffset(), f.getZOffset());
            }
        }
    }

    /** the panel normal turned by the bearing angle (Rodrigues) - like Create Legacy+'s contraption render, which turns
     *  by +angle around the positive axis whatever way the bearing faces */
    private Vec3d worldNormal() {
        EnumFacing.Axis ax = getFacing().getAxis();
        Vec3d k = new Vec3d(ax == EnumFacing.Axis.X ? 1 : 0, ax == EnumFacing.Axis.Y ? 1 : 0, ax == EnumFacing.Axis.Z ? 1 : 0);
        double a = Math.toRadians(angle);
        Vec3d v = localNormal;
        return v.scale(Math.cos(a)).add(k.crossProduct(v).scale(Math.sin(a))).add(k.scale(k.dotProduct(v) * (1 - Math.cos(a))));
    }

    public void electricalTick() {
        if(currentSource == null) return;
        if(attachedContraptionEntity == null || !isAssembled()) {
            panels = 0;
            currentSource.setCurrent(0);
            currentSource.setConductance(0.00001);
            seriesResistor.setResistance(1);
            irradiance = 0;
            return;
        }
        if(localNormal == null || world.getTotalWorldTime() % 40 == 0) scanContraption();
        if(panels == 0 || localNormal == null) return;
        if(ambientTemp <= ThermalBehaviour.ABSOLUTE_ZERO) {
            ambientTemp = ThermalBehaviour.getAmbientTemperature(world, pos);
            if(ambientTemp <= ThermalBehaviour.ABSOLUTE_ZERO) ambientTemp = 22f;
        }
        Vec3d n = worldNormal();
        double AM = getAM(world);
        float cloud = getWeather(world);
        irradiance = 0;
        if(AM != Double.POSITIVE_INFINITY) {
            double I0 = Math.min(SOLAR_CONSTANT, SOLAR_CONSTANT * Math.pow(0.7, Math.pow(AM, 0.678)) * ((pos.getY() - 70) / 250f * 0.04f + 1));
            double sun = sunAngle(world);
            Vec3d sunDir = new Vec3d(-Math.sin(sun), Math.cos(sun), 0);
            if(sunDir.y > 0) {
                Vec3d center = new Vec3d(pos.offset(getFacing(), 2)).add(.5, .5, .5);
                if(rayCastDelay-- <= 0) {
                    float vis = 1;
                    for(BlockPos hit : DDA(world, center.add(n), center.add(sunDir.scale(64)))) {
                        float l = lightFactor(world.getBlockState(hit));
                        if(l <= 0) { vis = 0; break; }
                        vis *= l;
                    }
                    sunVisibility = vis;
                    skyVisible = skyCheck(world, new BlockPos(center.add(n)));
                    rayCastDelay = world.rand.nextInt(41) + 10;
                }
                double t = 1 - cloud;
                double cos = Math.max(0, sunDir.dotProduct(n));
                double diffuse = skyVisible ? DIFFUSE_FRAC * sunDir.y * I0 * t * (1 + cloud) * ((1 + n.y) / 2) : 0;
                double reflected = skyVisible ? ALBEDO_FRAC * sunDir.y * I0 * t * ((1 - n.y) / 2) : 0;
                irradiance = I0 * sunVisibility * t * cos + diffuse + reflected;
            }
        }
        double[] r = IVCurve(irradiance, getCellTemp(irradiance, ambientTemp), currentSource.potentialDifference(), panels, 1);
        currentSource.setCurrent(r[0]);
        currentSource.setConductance(r[1]);
        seriesResistor.setResistance(RS * panels);
    }

    public int getPanels() { return panels; }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        Lang.translate("gui.solar_panel.info_header").forGoggles(tooltip);
        Lang.text("Panels: " + panels + " (series)").style(TextFormatting.GRAY).forGoggles(tooltip, 1);
        if(currentSource == null) return true;
        double v = Math.abs(currentSource.potentialDifference()), i = Math.abs(seriesResistor.current());
        Lang.text(NumberFormats.formatPrecise(v) + " V").style(TextFormatting.BLUE).forGoggles(tooltip, 1);
        Lang.text(NumberFormats.formatPrecise(i) + " A").style(TextFormatting.GREEN).forGoggles(tooltip, 1);
        Lang.text(NumberFormats.formatPrecise(v * i) + " W").style(TextFormatting.YELLOW).forGoggles(tooltip, 1);
        return true;
    }

    // ------------------------------------------------------------------ NBT
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        behaviours().write(tag, clientPacket);
        tag.setInteger("Panels", panels);
    }

    protected void read(NBTTagCompound tag, boolean clientPacket) {
        behaviours().read(tag, clientPacket);
        panels = tag.getInteger("Panels");
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        super.writeToNBT(compound);
        if(smart.beginWrite(compound, false)) write(compound, false);
        return compound;
    }

    @Override
    public void readFromNBT(NBTTagCompound compound) {
        super.readFromNBT(compound);
        if(smart.beginRead(compound, false)) read(compound, false);
    }

    @Override
    public void writePacket(TrackedByteBuf buf) throws IOException {
        super.writePacket(buf);
        NBTTagCompound t = new NBTTagCompound();
        if(smart.beginWrite(t, true)) write(t, true);
        SmartTileHelper.writeNbt(buf, t);
    }

    @Override
    public void readPacket(ByteBuf buf) throws IOException {
        super.readPacket(buf);
        NBTTagCompound t = SmartTileHelper.readNbt(buf);
        if(smart.beginRead(t, true)) read(t, true);
    }
}
