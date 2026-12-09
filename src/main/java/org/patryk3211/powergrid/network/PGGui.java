package org.patryk3211.powergrid.network;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.IGuiHandler;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import org.patryk3211.powergrid.PowerGrid;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

/**
 * Container / screen registry (1.20 menus): groups register an id with a server factory (Container) and a client
 * factory (GuiScreen, may be null on the server). Open with {@code player.openGui(PowerGrid.instance, id, world, x, y, z)}.
 */
public final class PGGui implements IGuiHandler {
    public interface Factory { @Nullable Object create(EntityPlayer player, World world, BlockPos pos); }

    private static final Map<Integer, Factory> SERVER = new HashMap<>();
    private static final Map<Integer, Factory> CLIENT = new HashMap<>();

    public static void register(int id, Factory server, @Nullable Factory client) {
        SERVER.put(id, server);
        if (client != null) CLIENT.put(id, client);
    }

    /** client side screens are added by the client group code */
    public static void registerClient(int id, Factory client) { CLIENT.put(id, client); }

    public static void init() {
        NetworkRegistry.INSTANCE.registerGuiHandler(PowerGrid.instance, new PGGui());
    }

    @Nullable
    @Override
    public Object getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        Factory f = SERVER.get(id);
        return f == null ? null : f.create(player, world, new BlockPos(x, y, z));
    }

    @Nullable
    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        Factory f = CLIENT.get(id);
        return f == null ? null : f.create(player, world, new BlockPos(x, y, z));
    }
}
