/*
 * Create: Power Grid Legacy - 1.12.2 port of Create: Power Grid by patryk3211 (Apache-2.0)
 * and Create: Power Chip by AmeliaCute (MIT). See NOTICE.
 */
package org.patryk3211.powergrid;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.collections.PGRegistry;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.network.PGNet;
import org.patryk3211.powergrid.network.WirePacket;
import org.patryk3211.powergrid.proxy.CommonProxy;

@Mod(modid = PowerGrid.MOD_ID, name = "Create: Power Grid Legacy", version = PowerGrid.VERSION,
        dependencies = "required-after:create;after:jei")
public class PowerGrid {
    public static final String MOD_ID = "powergrid";
    public static final String VERSION = "0.1.0";
    public static final Logger LOGGER = LogManager.getLogger("PowerGrid");
    static {
        // upstream PowerGrid.init: the solver logs through this (left null in the port -> NPE on client sync warnings)
        org.patryk3211.powergrid.electricity.sim.ElectricalNetwork.LOGGER = LOGGER;
    }

    @Mod.Instance(MOD_ID)
    public static PowerGrid instance;

    @SidedProxy(clientSide = "org.patryk3211.powergrid.proxy.ClientProxy", serverSide = "org.patryk3211.powergrid.proxy.CommonProxy")
    public static CommonProxy proxy;

    public static ResourceLocation asResource(String path) {
        return new ResourceLocation(MOD_ID, path);
    }

    public static boolean isPonderWorld(World world) {
        return world.getClass().getName().contains("Ponder");
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent e) {
        PGRegistry.init();   // first: blocks set the per-block config defaults
        ModdedConfigs.register(e.getModConfigurationDirectory());
        PGNet.register();
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(PGRegistry.class);
        MinecraftForge.EVENT_BUS.register(org.patryk3211.powergrid.collections.ModdedSoundEvents.class);
        proxy.preInit();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        org.patryk3211.powergrid.network.PGGui.init();
        proxy.init();
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent e) {
        org.patryk3211.powergrid.compat.CreateCompat.registerRecipes();
        proxy.postInit();
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent e) {
        e.registerServerCommand(new org.patryk3211.powergrid.commands.PowerGridCommand());
        e.registerServerCommand(new org.patryk3211.powergrid.commands.CircuitTestCommand());
    }

    @SubscribeEvent
    public void worldTick(TickEvent.WorldTickEvent e) {
        if (e.world.isRemote) return;
        if (e.phase == TickEvent.Phase.START) GlobalElectricNetworks.preTick(e.world);
        else GlobalElectricNetworks.postTick(e.world);
    }

    /** Create item application: right-click a block with an item to turn it into another (andesite casing + zinc = conductive casing) */
    @SubscribeEvent
    public void itemApplication(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        var held = e.getItemStack();
        if (held.isEmpty()) return;
        var state = e.getWorld().getBlockState(e.getPos());
        var to = org.patryk3211.powergrid.compat.CreateCompat.ItemApplication.apply(state.getBlock(), held);
        if (to == null) return;
        e.setCanceled(true);
        e.setCancellationResult(net.minecraft.util.EnumActionResult.SUCCESS);
        e.getEntityPlayer().swingArm(e.getHand());
        if (e.getWorld().isRemote) return;
        e.getWorld().setBlockState(e.getPos(), to.getDefaultState(), 3);
        e.getWorld().playSound(null, e.getPos(), net.minecraft.init.SoundEvents.BLOCK_METAL_PLACE, net.minecraft.util.SoundCategory.BLOCKS, 1, 1);
        if (!e.getEntityPlayer().isCreative()) held.shrink(1);
    }

    /** stress impact / capacity of our kinetic blocks for Create Legacy+ */
    @SubscribeEvent
    public void stressValues(nl.melonstudios.create.event.RegisterStressValuesEvent e) {
        for (var en : org.patryk3211.powergrid.config.BlockValues.IMPACT.entrySet()) {
            var b = PGRegistry.block(en.getKey());
            if (b != null) e.registerStress(b, en.getValue().floatValue());
        }
        for (var en : org.patryk3211.powergrid.config.BlockValues.CAPACITY.entrySet()) {
            var b = PGRegistry.block(en.getKey());
            if (b != null) e.registerCapacity(b, en.getValue().floatValue());
        }
    }

    @SubscribeEvent
    public void worldLoad(WorldEvent.Load e) {
        if (!e.getWorld().isRemote) GlobalElectricNetworks.getWorldNetworks(e.getWorld());
    }

    @SubscribeEvent
    public void worldUnload(WorldEvent.Unload e) {
        GlobalElectricNetworks.unloadWorld(e.getWorld());
    }

    @SubscribeEvent
    public void login(PlayerEvent.PlayerLoggedInEvent e) {
        sendWires(e.player);
    }

    @SubscribeEvent
    public void changeDim(PlayerEvent.PlayerChangedDimensionEvent e) {
        sendWires(e.player);
    }

    @SubscribeEvent
    public void respawn(PlayerEvent.PlayerRespawnEvent e) {
        sendWires(e.player);
    }

    private static void sendWires(net.minecraft.entity.player.EntityPlayer p) {
        if (p instanceof EntityPlayerMP mp)
            PGNet.sendTo(WirePacket.full(GlobalElectricNetworks.getWorldNetworks(mp.world).wires.values()), mp);
    }
}
