/*
 * Create: Power Components (formerly MoreGrid) by the MoreGrid contributors (https://github.com/W00PKER/CPG_MoreGrid, MIT) -
 * ported to Minecraft 1.12.2 as part of Create: Power Grid Legacy. See NOTICE.md / LICENSE-MIT-PowerComponents.md.
 * Port: upstream ModItems / ModSoundEvents / ModComponents in one class; the components join Power Grid's static
 * component registry from MoreGridGroup.init (before Power Grid's client registers component models).
 */
package com.feb.moregrid;

import com.feb.moregrid.component.*;
import com.feb.moregrid.component.buzzer.BuzzerComponent;
import com.feb.moregrid.component.rotary.KnobDirection;
import com.feb.moregrid.component.rotary.RotaryLayout;
import com.feb.moregrid.component.rotary.RotarySwitchComponent;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.patryk3211.powergrid.circuits.components.ComponentRegistry;
import org.patryk3211.powergrid.circuits.schematic.ComponentFootprint;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Mod(modid = MoreGrid.MOD_ID, name = "Create: Power Components (Legacy)", version = "1.3.0-legacy", dependencies = "required-after:powergrid")
public final class MoreGrid {
    public static final String MOD_ID = "moregrid";

    public static final SoundEvent ANNUNCIATOR = new SoundEvent(new ResourceLocation(MOD_ID, "annunciator")).setRegistryName(MOD_ID, "annunciator");

    private static final List<Item> ITEMS = new ArrayList<>();
    public static final Item TRANSFORMER = item("transformer", 64);
    public static final Item FUSE = item("fuse", 64);
    public static final Item SCR = item("scr", 64);
    public static final Item DRY_CELL = item("dry_cell", 16);
    public static final Item BUZZER = item("buzzer", 64);
    public static final Item DIP = item("dip", 64);
    public static final Item ROTARY_SWITCH = item("rotary_switch", 64);

    public static final CreativeTabs TAB = new CreativeTabs(MOD_ID) {
        @Override
        public ItemStack createIcon() {
            return new ItemStack(TRANSFORMER);
        }
    };

    static {
        for (Item i : ITEMS) i.setCreativeTab(TAB);
    }

    private static Item item(String id, int stack) {
        Item i = new Item().setRegistryName(MOD_ID, id).setTranslationKey(MOD_ID + "." + id).setMaxStackSize(stack);
        ITEMS.add(i);
        return i;
    }

    private static boolean registered;

    /** upstream ModComponents.onRegister - same ids, footprints and pads */
    public static void registerComponents() {
        if (registered) return;
        registered = true;
        reg("transformer", new TransformerComponent(fp(5, 4, "transformer")
                .addPad(0, 0, 0, "Primary 1", "P1")
                .addPad(0, 3, 1, "Primary 2", "P2")
                .addPad(4, 0, 2, "Secondary 1", "S1")
                .addPad(4, 3, 3, "Secondary 2", "S2")
                .withItem().withOutline().build()));
        reg("fuse", new FuseComponent(fp(5, 3, "fuse")
                .addPad(0, 1, 0)
                .addPad(4, 1, 1)
                .withItem().withOutline().build()));
        reg("scr", new SCRComponent(fp(3, 3, "scr")
                .addPad(0, 1, 0, "Anode", "+")
                .addPad(2, 1, 1, "Cathode", "-")
                .addPad(1, 0, 2, "Gate", "G")
                .withItem().withOutline().build()));
        reg("dry_cell", new DryCellComponent(fp(5, 3, "dry_cell")
                .addPad(0, 1, 0, "Positive", "+")
                .addPad(4, 1, 1, "Negative", "-")
                .withItem().withOutline().build()));
        reg("buzzer", new BuzzerComponent(fp(2, 2, "buzzer")
                .addPad(0, 0, 0, "Positive", "+")
                .addPad(1, 1, 1, "Negative", "-")
                .withItem().withOutline().build()));
        reg("dip", new DipComponent(fp(1, 2, "dip")
                .addPad(0, 0, 0)
                .addPad(0, 1, 1)
                .withItem().withOutline().build()));

        Map<RotaryLayout, ComponentFootprint> footprints = new EnumMap<>(RotaryLayout.class);
        for (RotaryLayout layout : RotaryLayout.values()) {
            ComponentFootprint.Builder builder = fp(3, 3, "rotary_switch")
                    .addPad(1, 2, RotarySwitchComponent.COMMON_PAD, "Common", "C");
            for (int throwNumber = 1; throwNumber <= layout.throwCount(); throwNumber++) {
                KnobDirection pad = layout.throwPad(throwNumber);
                builder.addPad(pad.padX(), pad.padY(), throwNumber, "Position " + throwNumber, Integer.toString(throwNumber));
            }
            footprints.put(layout, builder.withItem().withOutline().build());
        }
        reg("rotary_switch", new RotarySwitchComponent(footprints));
    }

    private static ComponentFootprint.Builder fp(int w, int h, String id) {
        return new ComponentFootprint.Builder(w, h, "component." + MOD_ID + "." + id, null);
    }

    private static void reg(String id, org.patryk3211.powergrid.circuits.components.Component component) {
        ComponentRegistry.register(new ResourceLocation(MOD_ID, id), component, MOD_ID + ":" + id, null);
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent e) {
        registerComponents();
        MinecraftForge.EVENT_BUS.register(this);
        if (e.getSide() == Side.CLIENT) {
            MinecraftForge.EVENT_BUS.register(new Client());
            com.feb.moregrid.component.rotary.RotarySwitchClientHandler.init();   // registers the knob partial before model baking
        }
    }

    @SubscribeEvent
    public void registerItems(RegistryEvent.Register<Item> e) {
        e.getRegistry().registerAll(ITEMS.toArray(new Item[0]));
    }

    @SubscribeEvent
    public void registerSounds(RegistryEvent.Register<SoundEvent> e) {
        e.getRegistry().register(ANNUNCIATOR);
    }

    public static class Client {
        @SubscribeEvent
        public void models(ModelRegistryEvent e) {
            for (Item i : ITEMS)
                ModelLoader.setCustomModelResourceLocation(i, 0, new ModelResourceLocation(i.getRegistryName(), "inventory"));
        }
    }
}
