/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * upstream ProxyElectricBehaviour + BridgeElectricBehaviour + the Forge FEBridgeEnergyStorage in one class. In proxy
 * mode the connector's terminals are the device's own nodes and the connector (de)activates the wires hung on it.
 */
package org.patryk3211.powergrid.electricity.deviceconnector;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.energy.CapabilityEnergy;
import org.patryk3211.powergrid.base.ISmartTile;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.IElectricEntity;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.electricity.sim.node.OwnedFloatingNode;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.utility.Mth;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Supplier;

public class BridgeElectricBehaviour extends ElectricBehaviour {
    public static final float MAXIMUM_RESISTANCE = 1000;

    private final BlockPos target;
    private final Supplier<ElectricWire> converterWire;
    @Nullable private ElectricBehaviour main;
    private boolean fe;
    private boolean resolved;
    private boolean initialized;
    private boolean fetching;
    private int cooldownTicks;
    private long amount;
    public long currentRate;

    public <T extends ISmartTile & IElectricEntity> BridgeElectricBehaviour(T be, BlockPos target, Supplier<ElectricWire> converterWire) {
        super(be, true);
        this.target = target;
        this.converterWire = converterWire;
    }

    public static float voltToFE() {
        return ModdedConfigs.server().electricity.forgeEnergyPerVolt.getF();
    }

    public static float wattToFE() {
        return ModdedConfigs.server().electricity.forgeEnergyPerWatt.getF();
    }

    private void resolve() {
        var world = getWorld();
        if(!world.isBlockLoaded(target, false))
            return;
        var m = get(world, target, TYPE);
        if(m != null && !(m instanceof BridgeElectricBehaviour)) {
            main = m;
            resolved = true;
            return;
        }
        if(DeviceConnectorBlock.hasEnergyStorage(world, target, getBlockState().getValue(DeviceConnectorBlock.FACING).getOpposite())) {
            fe = true;
            resolved = true;
        }
    }

    /**
     * a device behaviour still in the world; a proxy (a non-owner winding block, a second commutator...) is never added
     * itself, its main block's behaviour is - checking only isAdded() dropped the proxy every other tick, so half the
     * connector's terminals looked missing when a wire was hung on it
     */
    private static boolean alive(ElectricBehaviour b) {
        if(b.isAdded())
            return true;
        return b instanceof org.patryk3211.powergrid.electricity.base.ProxyElectricBehaviour p && p.isProxying()
                && p.getMainBehaviour().map(ElectricBehaviour::isAdded).orElse(false);
    }

    public boolean isProxy() {
        return main != null;
    }

    public boolean isFE() {
        return fe;
    }

    public long getBufferedAmount() {
        return amount;
    }

    private List<OwnedFloatingNode> mainNodes() {
        return main.getExternalNodes();
    }

    @Override
    public void joinNetwork(@Nonnull ElectricalNetwork network, int externalIndex) {
        if(main != null) main.joinNetwork(network, externalIndex);
        else super.joinNetwork(network, externalIndex);
    }

    @Nullable
    @Override
    public OwnedFloatingNode getTerminal(int index) {
        if(main != null) return main.getTerminal(index);
        return super.getTerminal(index);
    }

    @Override
    public boolean hasTerminal(int terminal) {
        if(main != null) return main.hasTerminal(terminal) && terminal < 2;
        return resolved && super.hasTerminal(terminal);
    }

    @Override
    public List<OwnedFloatingNode> getExternalNodes() {
        if(main != null && !fetching) {
            fetching = true;
            try { return mainNodes(); } finally { fetching = false; }
        }
        return super.getExternalNodes();
    }

    private void proxyWires(boolean active) {
        var nets = GlobalElectricNetworks.getWorldNetworks(getWorld());
        for(int i = 0; i < 2; i++)
            for(var w : new java.util.ArrayList<>(nets.wiresAt(new BlockWireEndpoint(getPos(), i)))) {
                if(active) nets.activate(w);
                else nets.deactivate(w);
            }
    }

    @Override
    public void initialize() {
        if(!resolved)
            resolve();
        if(!resolved)
            return;
        initialized = true;
        if(main != null) {
            if(!getWorld().isRemote)
                proxyWires(true);
        } else {
            super.initialize();
        }
    }

    @Override
    public void unload() {
        if(main != null) {
            if(!getWorld().isRemote) proxyWires(false);
        } else if(initialized) {
            super.unload();
        }
    }

    @Override
    public void remove() {
        if(main != null) {
            if(!getWorld().isRemote) {
                var nets = GlobalElectricNetworks.getWorldNetworks(getWorld());
                for(int i = 0; i < 2; i++)
                    for(var w : new java.util.ArrayList<>(nets.wiresAt(new BlockWireEndpoint(getPos(), i))))
                        nets.removeWire(w, true);
            }
        } else if(initialized) {
            super.remove();
        }
    }

    @Override
    public void read(NBTTagCompound nbt, boolean clientPacket) {
        super.read(nbt, clientPacket);
        amount = nbt.getLong("Energy");
        if(clientPacket)
            currentRate = nbt.getLong("Rate");
    }

    @Override
    public void write(NBTTagCompound nbt, boolean clientPacket) {
        super.write(nbt, clientPacket);
        if(fe) {
            nbt.setLong("Energy", amount);
            if(clientPacket)
                nbt.setLong("Rate", currentRate);
        }
    }

    @Override
    public void tick() {
        super.tick();
        var world = getWorld();
        if(!resolved) {
            initialize();
            if(!resolved && !world.isRemote && ++cooldownTicks >= 5)
                world.destroyBlock(getPos(), true);
            return;
        }
        if(main != null) {
            // the device unloaded / was replaced: let go of its nodes, attach again when it is back
            var now = get(world, target, TYPE);
            if(now != main || !alive(main)) {
                if(!world.isRemote) proxyWires(false);
                main = null;
                resolved = false;
                initialized = false;
            }
            return;
        }
        if(!fe)
            return;
        var wire = converterWire.get();
        charge(wire);
        var moved = moveEnergy();
        if(!world.isRemote) {
            if(moved != currentRate) {
                currentRate = moved;
                blockEntity.sendData();
            }
        } else if(moved == 0) {
            amount = Math.max(amount - currentRate, 0);
        }
        manageWire(wire);
    }

    // ---- upstream IFEBridgeHandler
    private void charge(ElectricWire wire) {
        float wattsToFE = wattToFE();
        long maxCharge = (long) (Math.abs(wire.potentialDifference()) * voltToFE());
        var I = wire.current();
        var newAmount = Math.min(amount + Mth.floor(I * I * wire.getResistance() * wattsToFE), maxCharge);
        if(newAmount != amount) {
            amount = newAmount;
            blockEntity.self().markDirty();
        }
    }

    private long moveEnergy() {
        if(amount <= 0)
            return 0;
        var facing = getBlockState().getValue(DeviceConnectorBlock.FACING);
        var neighbour = getWorld().getTileEntity(target);
        if(neighbour == null || !neighbour.hasCapability(CapabilityEnergy.ENERGY, facing.getOpposite()))
            return 0;
        var handler = neighbour.getCapability(CapabilityEnergy.ENERGY, facing.getOpposite());
        if(handler == null)
            return 0;
        int received = handler.receiveEnergy((int) Math.min(Integer.MAX_VALUE, amount), getWorld().isRemote);
        if(!getWorld().isRemote)
            amount -= received;
        return received;
    }

    private void manageWire(ElectricWire wire) {
        var V = Math.abs(wire.potentialDifference());
        long maxCharge = (long) (V * voltToFE());
        long missingCharge = maxCharge - amount;
        if(missingCharge <= 0) {
            wire.setResistance(MAXIMUM_RESISTANCE);
            return;
        }
        float targetWatts = missingCharge / wattToFE();
        float resistance = (float) (V * V / targetWatts);
        if(resistance > 0) {
            wire.setResistance(Math.min(resistance, MAXIMUM_RESISTANCE));
        } else {
            wire.setResistance(MAXIMUM_RESISTANCE);
        }
    }
}
