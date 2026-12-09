package org.patryk3211.powergrid.electricity.wire;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;

import javax.annotation.Nullable;

/**
 * One hanging wire between two terminals (upstream HangingWireEntity). The 1.12 port keeps wires in world data rather than
 * as entities, so a wire never goes missing with an unloaded chunk in the middle of a long line; it conducts while both
 * of its terminal blocks are loaded. Resistance = items used x the material's resistance per item (upstream rule).
 */
public final class WireConnection {
    public final long id;
    public final BlockWireEndpoint endpoint1, endpoint2;
    public final WireType type;
    public final int itemCount;
    public final int color;   // -1 = natural

    // ---- runtime (server)
    @Nullable public transient ElectricWire wire;
    public float temperature = ThermalBehaviour.STANDARD_TEMPERATURE;
    public int overheatTicks;
    // ---- client
    public transient double clientCurrent;
    /** string lights: bulb colours (RGB, cycled along the cord; null = warm white), filament glow 0..1 (synced) */
    @Nullable public int[] pattern;
    public transient float glow, filament = 20f;
    public transient boolean lit;
    /** string lights: the bulb loads between the two conductors at each end (upstream pWire1 / pWire2) */
    @Nullable public transient ElectricWire load1, load2;

    /** the conductor-0 wire of a string light cord: the one that carries the bulbs */
    public boolean isStringLight() { return type.id.equals("string_light_cord") && endpoint1.getTerminal() == 0; }
    @Nullable public transient CurveParameters curve;
    public transient Vec3d origin;

    public WireConnection(long id, BlockWireEndpoint e1, BlockWireEndpoint e2, WireType type, int itemCount, int color) {
        this.id = id; this.endpoint1 = e1; this.endpoint2 = e2; this.type = type; this.itemCount = itemCount; this.color = color;
    }

    public float resistance() { return Math.max(1e-6f, itemCount * type.resistancePerItem); }

    public boolean touches(IWireEndpoint e) { return endpoint1.equals(e) || endpoint2.equals(e); }

    public boolean connects(IWireEndpoint a, IWireEndpoint b) {
        return endpoint1.equals(a) && endpoint2.equals(b) || endpoint1.equals(b) && endpoint2.equals(a);
    }

    public double current() { return wire == null ? 0 : wire.current(); }

    public NBTTagCompound write() {
        NBTTagCompound t = new NBTTagCompound();
        t.setLong("Id", id);
        t.setTag("E1", endpoint1.serialize());
        t.setTag("E2", endpoint2.serialize());
        t.setString("Type", type.id);
        t.setInteger("Count", itemCount);
        t.setInteger("Color", color);
        t.setFloat("Temperature", temperature);
        if (pattern != null) t.setIntArray("Pattern", pattern);
        return t;
    }

    public static WireConnection read(NBTTagCompound t) {
        WireConnection w = new WireConnection(t.getLong("Id"), BlockWireEndpoint.read(t.getCompoundTag("E1")), BlockWireEndpoint.read(t.getCompoundTag("E2")),
                WireType.get(t.getString("Type")), t.getInteger("Count"), t.hasKey("Color") ? t.getInteger("Color") : -1);
        if (t.hasKey("Temperature")) w.temperature = t.getFloat("Temperature");
        if (t.hasKey("Pattern") && t.getIntArray("Pattern").length > 0) w.pattern = t.getIntArray("Pattern");
        return w;
    }

    /** client: rebuild the hanging curve from the terminal positions (upstream: entity at the midpoint, y = terminal 1) */
    public void updateCurve(World world) {
        Vec3d t1 = end(world, endpoint1), t2 = end(world, endpoint2);
        origin = new Vec3d((t1.x + t2.x) * 0.5, t1.y, (t1.z + t2.z) * 0.5);
        curve = new CurveParameters(t1, t2, type.horizontalCoefficient, type.verticalCoefficient, type.wireThickness);
    }

    /** where this wire ends: the terminal, or for a cord the socket's plug spot (both conductors share it) */
    private Vec3d end(World world, BlockWireEndpoint e) {
        if(type.cord && world.isBlockLoaded(e.getPos(), false)) {
            var state = world.getBlockState(e.getPos());
            if(state.getBlock() instanceof org.patryk3211.powergrid.electricity.socket.SocketBlock socket) {
                var o = socket.socket(state.getActualState(world, e.getPos())).getOrigin();
                return new Vec3d(e.getPos().getX() + o.x, e.getPos().getY() + o.y, e.getPos().getZ() + o.z);
            }
        }
        return e.getExactPosition(world);
    }

    @Override
    public String toString() { return "Wire#" + id + "[" + endpoint1 + " -> " + endpoint2 + ", " + type.id + " x" + itemCount + "]"; }
}
