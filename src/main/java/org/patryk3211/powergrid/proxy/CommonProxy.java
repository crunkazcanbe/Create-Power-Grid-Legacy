package org.patryk3211.powergrid.proxy;

import net.minecraft.world.World;

import javax.annotation.Nullable;

public class CommonProxy {
    public void preInit() {}
    public void init() {}
    public void postInit() {}
    public void scheduleClient(Runnable r) {}
    @Nullable public World clientWorld() { return null; }
    public boolean clientSneaking() { return false; }
}
