/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.equipment.zapper;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityWither;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.SPacketChangeGameState;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import java.util.ArrayList;
import java.util.List;

/** The zapper bolt (upstream ZapProjectileEntity): flies straight, sparks, hurts on hit, chains to neighbours. */
public class ZapProjectileEntity extends EntityThrowable {
    private float power;

    public ZapProjectileEntity(World world) {
        super(world);
        setSize(0.25f, 0.25f);
    }

    public ZapProjectileEntity(World world, EntityLivingBase owner, Vec3d pos, Vec3d velocity, float power) {
        super(world, owner);
        setSize(0.25f, 0.25f);
        setPosition(pos.x, pos.y, pos.z);
        motionX = velocity.x; motionY = velocity.y; motionZ = velocity.z;
        this.power = power;
    }

    @Override
    protected float getGravityVelocity() {
        return 0;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if(isInWater()) {
            setDead();
            return;
        }
        if(world.isRemote) {
            for(int i = 0; i < 4; ++i)
                world.spawnParticle(EnumParticleTypes.CRIT_MAGIC, posX, posY, posZ, rand.nextFloat() - 0.5f, rand.nextFloat() - 0.5f, rand.nextFloat() - 0.5f);
        }
        if(ticksExisted > 100)
            setDead();
    }

    private DamageSource zap() {
        return new EntityDamageSourceIndirect("zap", this, getThrower()).setProjectile();
    }

    @Override
    protected void onImpact(RayTraceResult hit) {
        if(world.isRemote)
            return;
        if(hit.typeOfHit == RayTraceResult.Type.ENTITY && hit.entityHit != null && hit.entityHit != getThrower()) {
            hitEntity(hit.entityHit);
        } else if(hit.typeOfHit == RayTraceResult.Type.BLOCK) {
            ((WorldServer) world).spawnParticle(EnumParticleTypes.FIREWORKS_SPARK, hit.hitVec.x, hit.hitVec.y, hit.hitVec.z, 12, 0.1, 0.1, 0.1, 0.1);
        }
        setDead();
    }

    private void hitEntity(Entity target) {
        if(!target.isEntityAlive())
            return;
        if(target instanceof EntityWither wither && wither.isArmored())
            return;
        float damage = 8 * power;
        var source = zap();
        List<Entity> affected = world.getEntitiesInAABBexcluding(target, target.getEntityBoundingBox().grow(2),
                e -> e instanceof EntityLivingBase && e != getThrower() && !e.isEntityInvulnerable(source));
        damage /= Math.min(affected.size() + 1, 3);
        if(!target.attackEntityFrom(source, damage))
            return;
        spark(target);
        if(power > 0.6f) {
            List<Entity> damaged = new ArrayList<>();
            for(var e : affected) {
                if(e.attackEntityFrom(source, damage)) {
                    damaged.add(e);
                    arc(target, e);
                }
                if(damaged.size() >= 2)
                    break;
            }
        }
        if(target instanceof EntityEnderman)
            return;
        if(target instanceof EntityLivingBase && getThrower() instanceof EntityPlayerMP owner && target instanceof net.minecraft.entity.player.EntityPlayer && target != owner)
            owner.connection.sendPacket(new SPacketChangeGameState(6, 0.0F));
    }

    private void spark(Entity e) {
        ((WorldServer) world).spawnParticle(EnumParticleTypes.CRIT_MAGIC, e.posX, e.posY + e.height / 2, e.posZ, 20, e.width / 2, e.height / 2, e.width / 2, 0.2);
    }

    /** an arc between two chained targets (upstream ZapProjectileS2CPacket lightning) */
    private void arc(Entity a, Entity b) {
        Vec3d p = new Vec3d(a.posX, a.posY + a.height / 2, a.posZ), q = new Vec3d(b.posX, b.posY + b.height / 2, b.posZ);
        for(int i = 0; i <= 10; i++) {
            Vec3d m = p.add(q.subtract(p).scale(i / 10.0));
            ((WorldServer) world).spawnParticle(EnumParticleTypes.FIREWORKS_SPARK, m.x, m.y, m.z, 1, 0.05, 0.05, 0.05, 0);
        }
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound compound) {
        super.writeEntityToNBT(compound);
        compound.setFloat("Power", power);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound compound) {
        super.readEntityFromNBT(compound);
        power = compound.getFloat("Power");
    }
}
