/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.deviceconnector;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.TextFormatting;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.IHaveGoggleInformation;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.Rotation4ElectricBlock;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.NumberFormats;
import org.patryk3211.powergrid.utility.Unit;

import java.util.List;

public class DeviceConnectorBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation, Rotation4ElectricBlock.IRotation4Holder {
    protected BridgeElectricBehaviour proxyBehaviour;
    protected ElectricWire converterWire;
    private int rotation;

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        var facing = getBlockState().getValue(DeviceConnectorBlock.FACING);
        proxyBehaviour = new BridgeElectricBehaviour(this, pos.offset(facing), () -> converterWire);
        electricBehaviour = proxyBehaviour;
        behaviours.add(electricBehaviour);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        converterWire = builder.connect(100, builder.terminalNode(0), builder.terminalNode(1));
    }

    @Override public int getRotation4() { return rotation; }

    @Override
    public void setRotation4(int rotation) {
        this.rotation = rotation & 3;
        markDirty();
        sendData();
        if(world != null)
            world.markBlockRangeForRenderUpdate(pos, pos);
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        int old = rotation;
        rotation = tag.getInteger("Rotation") & 3;
        if(clientPacket && old != rotation && world != null)
            world.markBlockRangeForRenderUpdate(pos, pos);
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.setInteger("Rotation", rotation);
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        if(!proxyBehaviour.isFE())
            return false;
        Lang.translate("gui.device_connector.info_header").forGoggles(tooltip);
        Lang.translate("gui.device_connector.supplying").style(TextFormatting.GRAY).forGoggles(tooltip);
        var A = Math.abs(converterWire.current());
        Lang.number(proxyBehaviour.currentRate).text(" ").add(Lang.translate("gui.device_connector.supplying.unit")).style(TextFormatting.AQUA)
                .add(Lang.translate("gui.device_connector.for").text(NumberFormats.formatConstant(A * A * converterWire.getResistance())).text(" ")
                        .add(Unit.POWER.get()).style(TextFormatting.DARK_GRAY))
                .forGoggles(tooltip, 1);
        Lang.translate("gui.device_connector.buffered").style(TextFormatting.GRAY).forGoggles(tooltip);
        var V = Math.abs(converterWire.potentialDifference());
        Lang.number(proxyBehaviour.getBufferedAmount()).text(" ").add(Lang.translate("gui.device_connector.buffered.unit")).style(TextFormatting.AQUA)
                .add(Lang.translate("gui.device_connector.for").text(NumberFormats.formatConstant(V)).text(" ")
                        .add(Unit.VOLTAGE.get()).style(TextFormatting.DARK_GRAY))
                .forGoggles(tooltip, 1);
        return true;
    }
}
