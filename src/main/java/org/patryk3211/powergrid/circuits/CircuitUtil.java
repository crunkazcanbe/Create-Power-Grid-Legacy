package org.patryk3211.powergrid.circuits;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import org.patryk3211.powergrid.network.PGNet;

import javax.annotation.Nullable;

/** small 1.20 API stand-ins used by the circuits port (catnip VecHelper, ItemStack tag helpers, tracking sends) */
public final class CircuitUtil {
    private CircuitUtil() {}

    /** catnip VecHelper.rotateCentered: rotate around (0.5, 0.5, 0.5) by deg degrees about axis */
    public static Vec3d rotateCentered(Vec3d v, double deg, EnumFacing.Axis axis) {
        Vec3d c = v.subtract(.5, .5, .5);
        double r = Math.toRadians(deg), cos = Math.cos(r), sin = Math.sin(r);
        switch (axis) {
            case X: c = new Vec3d(c.x, c.y * cos - c.z * sin, c.z * cos + c.y * sin); break;
            case Y: c = new Vec3d(c.x * cos + c.z * sin, c.y, c.z * cos - c.x * sin); break;
            default: c = new Vec3d(c.x * cos - c.y * sin, c.y * cos + c.x * sin, c.z); break;
        }
        return c.add(.5, .5, .5);
    }

    public static NBTTagCompound orCreateTag(ItemStack stack) {
        if (!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
        return stack.getTagCompound();
    }

    @Nullable
    public static Item item(String id) {
        return net.minecraftforge.fml.common.registry.ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
    }

    public static void sendToTracking(IMessage msg, TileEntity te) {
        PGNet.CHANNEL.sendToAllAround(msg, new NetworkRegistry.TargetPoint(te.getWorld().provider.getDimension(),
                te.getPos().getX() + .5, te.getPos().getY() + .5, te.getPos().getZ() + .5, 96));
    }
}
