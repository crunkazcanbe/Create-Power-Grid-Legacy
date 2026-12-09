package org.patryk3211.powergrid.base;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import javax.annotation.Nullable;

/** 1.20 BlockPlaceContext stand-in built from 1.12 getStateForPlacement arguments. */
public final class PlaceContext {
    public final World world;
    public final BlockPos pos;
    public final EnumFacing clickedFace;
    public final float hitX, hitY, hitZ;
    @Nullable public final EntityLivingBase placer;

    public PlaceContext(World world, BlockPos pos, EnumFacing clickedFace, float hitX, float hitY, float hitZ, @Nullable EntityLivingBase placer) {
        this.world = world; this.pos = pos; this.clickedFace = clickedFace; this.hitX = hitX; this.hitY = hitY; this.hitZ = hitZ; this.placer = placer;
    }

    public EnumFacing getClickedFace() { return clickedFace; }
    public BlockPos getClickedPos() { return pos; }
    public World getLevel() { return world; }
    public Vec3d getClickLocation() { return new Vec3d(pos.getX() + hitX, pos.getY() + hitY, pos.getZ() + hitZ); }

    @Nullable public EntityPlayer getPlayer() { return placer instanceof EntityPlayer ? (EntityPlayer) placer : null; }
    public boolean isSneaking() { return placer != null && placer.isSneaking(); }

    public EnumFacing getHorizontalDirection() { return placer == null ? EnumFacing.NORTH : placer.getHorizontalFacing(); }

    /** the axis-aligned direction the placer looks along (1.20 getNearestLookingDirection) */
    public EnumFacing getNearestLookingDirection() {
        if (placer == null) return EnumFacing.NORTH;
        Vec3d l = placer.getLookVec();
        return EnumFacing.getFacingFromVector((float) l.x, (float) l.y, (float) l.z);
    }
}
