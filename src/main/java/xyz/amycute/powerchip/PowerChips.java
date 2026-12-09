/*
 * Create: Power Chip by AmeliaCute (https://github.com/AmeliaCute/Create-Power-Chip, MIT) -
 * ported to Minecraft 1.12.2 as part of Create: Power Grid Legacy. See NOTICE.md / LICENSE-MIT-PowerChip.md.
 */
package xyz.amycute.powerchip;

import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.patryk3211.powergrid.circuits.components.ComponentRegistry;
import org.patryk3211.powergrid.circuits.schematic.ComponentFootprint;
import org.patryk3211.powergrid.collections.PGRegistry;

import java.util.*;

@Mod(modid = PowerChips.MOD_ID, name = "Create: Power Chip (Legacy)", version = "2.1.2-legacy", dependencies = "required-after:powergrid")
public class PowerChips {
    public static final String MOD_ID = "powerchip";
    public static final String NBT_SCHEMATIC = "Schematic";

    public static Item CHIP_CASING, INCOMPLETE_CHIP;
    public static final Map<Integer, Item> CHIPS = new LinkedHashMap<>();
    private static final List<Item> ITEMS = new ArrayList<>();

    public static final Map<Integer, ChipComponent> CHIP_COMPONENTS = new LinkedHashMap<>();
    public static IOPinComponent IO_PIN_COMPONENT;
    public static ChipNameComponent CHIP_NAME_COMPONENT;

    public static String chipId(int pinCount) {
        return pinCount == 8 ? "chip" : "chip_" + pinCount;   // compatibility with older versions (upstream)
    }

    /** called from Power Grid's PowerChipGroup.init (before Power Grid's client registers component models) */
    public static void registerComponents() {
        if(IO_PIN_COMPONENT != null) return;
        for(int pinCount : ChipComponent.SIZES) {
            int cols = pinCount / 2;
            int rows = pinCount >= 20 ? 4 : pinCount >= 10 ? 3 : 2;
            var builder = new ComponentFootprint.Builder(cols, rows, "component." + MOD_ID + ".chip", null);
            for(int pin = 0; pin < pinCount; pin++) {
                int col = pin % cols;
                int row = (pin / cols == 0) ? 0 : rows - 1;
                builder.addPad(col, row, pin, "PIN " + (pin + 1), Integer.toString(pin + 1));
            }
            var c = new ChipComponent(builder.withOutline().build(), pinCount);
            CHIP_COMPONENTS.put(pinCount, ComponentRegistry.register(new ResourceLocation(MOD_ID, chipId(pinCount)), c, MOD_ID + ":" + chipId(pinCount), null));
        }
        IO_PIN_COMPONENT = ComponentRegistry.register(new ResourceLocation(MOD_ID, "io_pin"),
                new IOPinComponent(new ComponentFootprint.Builder(1, 1, "component." + MOD_ID + ".io_pin", null).addPad(0, 0, 0, "Pin", null).build()),
                "minecraft:gold_nugget", "nuggetGold");
        CHIP_NAME_COMPONENT = ComponentRegistry.register(new ResourceLocation(MOD_ID, "chip_name"),
                new ChipNameComponent(new ComponentFootprint.Builder(1, 1, "component." + MOD_ID + ".chip_name", null).withItem().withOutline().build()),
                "minecraft:name_tag", null);
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent e) {
        registerComponents();
        CHIP_CASING = item("chip_casing");
        INCOMPLETE_CHIP = item("incomplete_chip");
        for(int pinCount : ChipComponent.SIZES)
            CHIPS.put(pinCount, item(chipId(pinCount)));
        MinecraftForge.EVENT_BUS.register(this);
        if(e.getSide() == Side.CLIENT)
            MinecraftForge.EVENT_BUS.register(new Client());
    }

    private static Item item(String id) {
        Item i = new Item().setRegistryName(MOD_ID, id).setTranslationKey(MOD_ID + "." + id).setCreativeTab(PGRegistry.TAB);
        ITEMS.add(i);
        return i;
    }

    @SubscribeEvent
    public void registerItems(RegistryEvent.Register<Item> e) {
        e.getRegistry().registerAll(ITEMS.toArray(new Item[0]));
    }

    @SubscribeEvent
    public void registerRecipes(RegistryEvent.Register<IRecipe> e) {
        e.getRegistry().register(new ChipRecipe().setRegistryName(MOD_ID, "chip_from_board"));
    }

    /** upstream data/powerchip/recipe/mixing/chip_casing.json on Create Legacy+'s mixer */
    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent e) {
        try {
            nl.melonstudios.create.recipe.server.MixingRecipes.instance.addRecipe(MOD_ID + ":chip_casing", new nl.melonstudios.create.recipe.MixingRecipe(
                    Arrays.asList(com.melonstudios.melonlib.recipe.Ingredient.of(new ItemStack(Items.QUARTZ), false),
                            com.melonstudios.melonlib.recipe.Ingredient.of(new ItemStack(Items.COAL), false),
                            com.melonstudios.melonlib.recipe.Ingredient.of("nuggetIron"),
                            com.melonstudios.melonlib.recipe.Ingredient.of("nuggetCopper")),
                    Collections.singletonList(com.melonstudios.melonlib.recipe.FluidIngredient.of(new FluidStack(FluidRegistry.WATER, 100))),
                    Collections.singletonList(new ItemStack(CHIP_CASING)), Collections.emptyList(), 1, 100));
        } catch(Exception ex) {
            org.patryk3211.powergrid.PowerGrid.LOGGER.warn("Power Chip: chip casing mixing recipe not registered", ex);
        }
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent e) {
        e.registerServerCommand(new ChipCommand());
    }

    /** upstream EasterEggNameFormatter: the authors' names in pink */
    private static final Set<UUID> GOONING_UUIDS = new HashSet<>(Arrays.asList(
            UUID.fromString("e33c9383-1949-4848-9456-e16c88a67b77"),
            UUID.fromString("30c8af5c-7965-45ff-8da4-f36896c36bb0"),
            UUID.fromString("e90240dd-92d2-4a08-b241-55896ae04c94")));

    @SubscribeEvent
    public void nameFormat(PlayerEvent.NameFormat e) {
        if(!GOONING_UUIDS.contains(e.getEntityPlayer().getUniqueID())) return;
        String text = "❤ " + e.getUsername();
        StringBuilder sb = new StringBuilder();
        for(int i = 0; i < text.length(); i++)
            sb.append(i < text.length() / 2 ? "§d§l" : "§5§l").append(text.charAt(i));   // 1.12 has no RGB text: pink -> purple
        e.setDisplayname(sb.append("§r").toString());
    }

    /** /powerchip compile: turn the held circuit board (with a design that has IO pins) into chips */
    public static class ChipCommand extends CommandBase {
        @Override public String getName() { return MOD_ID; }
        @Override public String getUsage(ICommandSender s) { return "/powerchip compile"; }
        @Override public int getRequiredPermissionLevel() { return 2; }

        @Override
        public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
            if(args.length != 1 || !"compile".equals(args[0])) throw new CommandException(getUsage(sender));
            EntityPlayerMP player = getCommandSenderAsPlayer(sender);
            ItemStack held = player.getHeldItemMainhand();
            String prefix = MOD_ID + ".command.compile.";
            if(CHIPS.containsValue(held.getItem())) throw new CommandException(prefix + ChipAssembly.Failure.ALREADY_COMPILED.key());
            var result = ChipAssembly.convert(held, held.getCount());
            if(!result.ok()) throw new CommandException(prefix + result.failure.key());
            player.setHeldItem(EnumHand.MAIN_HAND, result.stack);
            sender.sendMessage(new TextComponentTranslation(prefix + "success", result.stack.getCount()));
        }
    }

    public static class Client {
        @SubscribeEvent
        public void models(ModelRegistryEvent e) {
            for(Item i : ITEMS)
                ModelLoader.setCustomModelResourceLocation(i, 0, new ModelResourceLocation(i.getRegistryName(), "inventory"));
        }
    }

}
