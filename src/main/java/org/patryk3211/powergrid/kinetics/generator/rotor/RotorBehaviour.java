/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.generator.rotor;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.base.BehaviourType;
import org.patryk3211.powergrid.base.ISmartTile;
import org.patryk3211.powergrid.base.SegmentedBehaviour;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.collections.PGRegistry;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.sim.special.IRotor;
import org.patryk3211.powergrid.kinetics.generator.IRotorAssemblyPart;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

/**
 * A segment of a spinning rotor assembly (clutch + induction rotors + commutators along one axis). The controller holds
 * the shared angular velocity and inertia; forces from the clutch (PD speed control towards the Create shaft speed) and
 * from generator couplings (back torque / motor torque) are summed each tick, friction per segment, overspeed breaks it.
 */
public class RotorBehaviour extends SegmentedBehaviour<RotorBehaviour> implements IRotor, ElectricBehaviour.SyncAppender {
    public static final BehaviourType<RotorBehaviour> TYPE = new BehaviourType<>("generator_rotor");
    private static final int OVERSPEED_TICKS = 5;
    public static final DamageSource SPINNING_ROTOR = new DamageSource("spinning_rotor");
    /** set by the client group: starts the looping generator sound for a controller */
    public static java.util.function.Consumer<RotorBehaviour> SOUND_STARTER = r -> { };

    protected float totalForce = 0;
    public float prevForce = 0;
    protected float angularVelocity = 0;
    private final float individualInertia;

    private float inertia = 0;
    private int segmentCount = 0;
    private float oldAngVel = 0;

    // Angle is only for rendering and doesn't have to be saved.
    private float angle = 0;
    public float prevAngle = 0;
    private int overspeedTicks = 0;
    private int lazyCount = 0;

    private boolean hasSoundSource = false;
    private IForceSource forceSupplier = null;

    public float power;

    private final float damageRadius;
    private AxisAlignedBB hurtBB;
    private EnumFacing.Axis bbAxis;

    public RotorBehaviour(ISmartTile be, float inertia, float damageRadius) {
        super(be, ModdedConfigs.server().kinetics.generatorControls.rotorAssemblyMaxSize.get(),
                segment -> segment.getBlockState().getBlock() != PGRegistry.block("generator_clutch"));
        this.individualInertia = inertia;
        this.damageRadius = damageRadius;
    }

    public void forceSource(IForceSource availableForce) {
        this.forceSupplier = availableForce;
    }

    @Override
    protected List<RotorBehaviour> getConnected() {
        var world = getWorld();
        var state = getBlockState();
        if(!(state.getBlock() instanceof IRotorAssemblyPart assembly))
            return new ArrayList<>();
        var pos = getPos();
        List<RotorBehaviour> entities = new LinkedList<>();
        for(var dir : EnumFacing.values()) {
            if(!assembly.canConnect(state, dir))
                continue;
            var rotor = get(world, pos.offset(dir), TYPE);
            if(rotor == null)
                continue;
            var otherState = rotor.getBlockState();
            if(otherState.getBlock() instanceof IRotorAssemblyPart assemblyPart && assemblyPart.canConnect(otherState, dir.getOpposite()))
                entities.add(rotor);
        }
        return entities;
    }

    @Override
    public BehaviourType<RotorBehaviour> getType() {
        return TYPE;
    }

    @Override
    protected void makeController() {
        super.makeController();
        inertia = individualInertia;
        segmentCount = 1;
        oldAngVel = 0;
    }

    @Override
    protected void makePeripheral(RotorBehaviour controller) {
        super.makePeripheral(controller);
        hasSoundSource = false;
    }

    @Override
    public void read(net.minecraft.nbt.NBTTagCompound compound, boolean clientPacket) {
        super.read(compound, clientPacket);
        if(compound.hasKey("AngularVelocity")) {
            angularVelocity = compound.getFloat("AngularVelocity");
            if(Float.isNaN(angularVelocity))
                angularVelocity = 0;
            // every segment's sync carries the assembly speed: give it to the client's controller (which may be another block)
            if(clientPacket && getWorld() != null)
                getControllerOrThis().angularVelocity = angularVelocity;
        }
    }

    @Override
    public void write(net.minecraft.nbt.NBTTagCompound compound, boolean clientPacket) {
        super.write(compound, clientPacket);
        compound.setFloat("AngularVelocity", angularVelocity);
    }

    @Override
    public void segmentAdded(RotorBehaviour segment) {
        super.segmentAdded(segment);
        var momentum = angularVelocity * inertia + segment.angularVelocity * segment.individualInertia;
        inertia += segment.individualInertia;
        angularVelocity = momentum / inertia;
        segmentCount += 1;
    }

    @Override
    public void segmentRemoved(RotorBehaviour segment) {
        super.segmentRemoved(segment);
        inertia -= segment.individualInertia;
        segmentCount -= 1;
    }

    @Override
    public void applyTickForce(float force) {
        var controller = getControllerOrThis();
        if(controller.inertia <= 0)
            return;
        if(Math.abs(force) > 0.001f)
            controller.totalForce += force;
    }

    public float limitForce(float forceIn) {
        var controller = getControllerOrThis();
        if((forceIn > 0 && controller.angularVelocity > 0) || (forceIn < 0 && controller.angularVelocity < 0))
            return forceIn;
        var maxForce = controller.angularVelocity * 20f * controller.inertia;
        return Math.signum(forceIn) * Math.min(Math.abs(forceIn), Math.abs(maxForce));
    }

    @Override
    public float getAngularVelocity() {
        return getControllerOrThis().angularVelocity;
    }

    @Override
    public float getInertia() {
        return getControllerOrThis().inertia;
    }

    public float getAngle() {
        return getControllerOrThis().angle;
    }

    public float getPrevAngle() {
        return getControllerOrThis().prevAngle;
    }

    public static int getMaxRotationSpeed() {
        return ModdedConfigs.server().kinetics.generatorControls.rotorRPMMax.get();
    }

    public static float getRotorKp() {
        return ModdedConfigs.server().kinetics.generatorControls.rotorKp.getF();
    }

    public static float getRotorKd() {
        return ModdedConfigs.server().kinetics.generatorControls.rotorKd.getF();
    }

    public float getOldAngVel() {
        return getControllerOrThis().oldAngVel;
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        // upstream syncs every 100 ticks; sync more often here since the sync packet only covers electric blocks
        if(isController() && !getWorld().isRemote && (++lazyCount & 1) == 0)
            blockEntity.sendData();
    }

    @Override
    public void tick() {
        super.tick();
        if(isController() && getWorld().isRemote && !blockEntity.isVirtual()) {
            // client: no physics of its own (it has no force sources' real values and its friction pulled the shown speed to
            // 0 between syncs); the server's speed comes in with the tile sync, only the angle is animated here
            prevAngle = angle;
            angle = (angle + angularVelocity * 0.3f) % 360;
            if(Float.isNaN(angle)) angle = 0;
            if(prevAngle - angle > 180) prevAngle -= 360;
            if(angle - prevAngle > 180) prevAngle += 360;
            tickAudio();
        } else if(isController()) {
            var oldAV = getOldAngVel();
            var velocity = getAngularVelocity();

            float friction = Math.abs(velocity * 20f * inertia);
            friction = Math.min(friction, segmentCount * ModdedConfigs.server().kinetics.generatorControls.rotorSegmentFriction.getF());
            totalForce -= Math.signum(velocity) * friction;

            angularVelocity += totalForce / 20f / inertia;
            if(Math.abs(angularVelocity) < 0.01 || Float.isNaN(angularVelocity))
                angularVelocity = 0;

            forEachSegment(segment -> {
                if(segment.forceSupplier != null) {
                    var target = segment.forceSupplier.forceSpeed();
                    float Kp = getRotorKp();
                    float Kd = getRotorKd();
                    float deltaT = (target - angularVelocity);
                    if(target < 0)
                        deltaT = -deltaT;
                    deltaT = Math.max(0, deltaT);
                    float deltaAV = oldAV - angularVelocity;
                    float maxForce = segment.forceSupplier.sourceForce(angularVelocity);
                    float force = ((Kp * deltaT) + (Kd * deltaAV)) * 20f * inertia;
                    force = Math.min(Math.abs(force), maxForce) * Math.signum(target);
                    angularVelocity += force / 20f / inertia;
                    segment.forceSupplier.receiveUsedForce(maxForce == 0 ? 0 : Math.abs(force / maxForce));
                    totalForce += force;
                    power = force * getAngularVelocityRadians();
                }
            });
            prevForce = totalForce;
            totalForce = 0;

            if(!getWorld().isRemote) {
                var V = Math.abs(angularVelocity);
                var Vmax = getMaxRotationSpeed();
                if(V > Vmax) {
                    if(overspeedTicks++ >= OVERSPEED_TICKS) {
                        // Overspeed for too long
                        PowerGrid.LOGGER.info("Rotor at {} broke from overspeed ({} RPM)", getPos(), V);
                        getWorld().destroyBlock(getPos(), false);
                        checkConnectivity(this);
                    } else {
                        // Clamp to max speed, if something is still accelerating it, the rotor will be destroyed
                        angularVelocity = Vmax * Math.signum(angularVelocity);
                        blockEntity.sendData();
                    }
                } else {
                    overspeedTicks = 0;
                }
            }

            prevAngle = angle;
            angle = (angle + velocity * 0.3f) % 360;
            if(Float.isNaN(angle))
                angle = 0;
            if(prevAngle - angle > 180) prevAngle -= 360;
            if(angle - prevAngle > 180) prevAngle += 360;

            if(getWorld().isRemote)
                tickAudio();
            oldAngVel = angularVelocity;
        } else {
            angularVelocity = getAngularVelocity();
            prevAngle = getPrevAngle();
            angle = getAngle();
        }
        blockEntity.self().markDirty();
        damageCalc();
    }

    private void tickAudio() {
        if(!isController()) {
            hasSoundSource = false;
            return;
        }
        if(!hasSoundSource && Math.abs(angularVelocity) > 32) {
            SOUND_STARTER.accept(this);
            hasSoundSource = true;
        } else if(hasSoundSource && Math.abs(angularVelocity) < 32) {
            hasSoundSource = false;
        }
    }

    private void damageCalc() {
        if(damageRadius == 0 || !ModdedConfigs.server().kinetics.generatorControls.dangerousGenerators.get())
            return;
        var state = getBlockState();
        if(!state.getPropertyKeys().contains(AbstractRotorBlock.AXIS))
            return;
        var axis = state.getValue(AbstractRotorBlock.AXIS);
        var pos = getPos();
        if(bbAxis != axis || hurtBB == null) {
            bbAxis = axis;
            hurtBB = new AxisAlignedBB(
                    axis == EnumFacing.Axis.X ? pos.getX() : pos.getX() + 0.5 - damageRadius,
                    axis == EnumFacing.Axis.Y ? pos.getY() : pos.getY() + 0.5 - damageRadius,
                    axis == EnumFacing.Axis.Z ? pos.getZ() : pos.getZ() + 0.5 - damageRadius,
                    axis == EnumFacing.Axis.X ? pos.getX() + 1 : pos.getX() + 0.5 + damageRadius,
                    axis == EnumFacing.Axis.Y ? pos.getY() + 1 : pos.getY() + 0.5 + damageRadius,
                    axis == EnumFacing.Axis.Z ? pos.getZ() + 1 : pos.getZ() + 0.5 + damageRadius);
        }
        var world = getWorld();
        for(var e : world.getEntitiesWithinAABB(EntityLivingBase.class, hurtBB)) {
            var direction = new Vec3d(
                    axis == EnumFacing.Axis.X ? 0 : e.posX - pos.getX() - 0.5,
                    axis == EnumFacing.Axis.Y ? 0 : e.posY - pos.getY() - 0.5,
                    axis == EnumFacing.Axis.Z ? 0 : e.posZ - pos.getZ() - 0.5);
            var heading = direction.crossProduct(new Vec3d(
                    axis == EnumFacing.Axis.X ? 1 : 0,
                    axis == EnumFacing.Axis.Y ? 1 : 0,
                    axis == EnumFacing.Axis.Z ? 1 : 0));
            var velocity = heading.scale(-getAngularVelocityRadians() * 0.025);
            e.addVelocity(velocity.x, velocity.y, velocity.z);
            float d = (float) (velocity.length() / 0.16);
            if(!world.isRemote && d > 1)
                e.attackEntityFrom(SPINNING_ROTOR, d);
        }
    }

    @Override
    public void writeToSync(PacketBuffer buffer) {
        buffer.writeFloat(getControllerOrThis().getAngularVelocity());
    }

    @Override
    public void readFromSync(PacketBuffer buffer) {
        getControllerOrThis().angularVelocity = buffer.readFloat();
    }

    public interface IForceSource {
        float sourceForce(float velocity);
        float forceSpeed();
        default void receiveUsedForce(float percent) { }
    }

    @Nullable
    public static RotorBehaviour of(net.minecraft.tileentity.TileEntity te) {
        return get(te, TYPE);
    }
}
