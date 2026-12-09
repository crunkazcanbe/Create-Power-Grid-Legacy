package org.patryk3211.powergrid.client.groups;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.equipment.portablebattery.BatteryUtils;
import org.patryk3211.powergrid.equipment.zapper.ZapProjectileEntity;

import javax.annotation.Nullable;

/** client side of the Storage group: the zapper bolt is drawn by its spark particles only */
@SideOnly(Side.CLIENT)
public final class StorageClient {
    private StorageClient() {}

    public static void preInit() {
        BatteryUtils.CLIENT_PLAYER = () -> Minecraft.getMinecraft().player;
        RenderingRegistry.registerEntityRenderingHandler(ZapProjectileEntity.class, m -> new Render<ZapProjectileEntity>(m) {
            @Override
            public void doRender(ZapProjectileEntity entity, double x, double y, double z, float yaw, float pt) { }

            @Nullable
            @Override
            protected ResourceLocation getEntityTexture(ZapProjectileEntity entity) { return null; }
        });
    }

    public static void init() {
    }
}
