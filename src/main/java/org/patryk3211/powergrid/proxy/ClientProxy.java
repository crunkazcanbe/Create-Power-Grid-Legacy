package org.patryk3211.powergrid.proxy;

import net.minecraft.client.Minecraft;
import net.minecraft.world.World;

import javax.annotation.Nullable;

public class ClientProxy extends CommonProxy {
    @Override
    public void preInit() {
        org.patryk3211.powergrid.client.PGClient.preInit();
    }

    @Override
    public void init() {
        org.patryk3211.powergrid.client.PGClient.init();
    }

    @Override
    public void scheduleClient(Runnable r) { Minecraft.getMinecraft().addScheduledTask(r); }

    @Nullable
    @Override
    public World clientWorld() { return Minecraft.getMinecraft().world; }

    @Override
    public boolean clientSneaking() { return Minecraft.getMinecraft().player != null && Minecraft.getMinecraft().player.isSneaking(); }
}
