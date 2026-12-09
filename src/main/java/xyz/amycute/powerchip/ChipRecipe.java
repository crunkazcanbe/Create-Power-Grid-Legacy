/*
 * Create: Power Chip by AmeliaCute (MIT) - ported to Minecraft 1.12.2 for Create: Power Grid Legacy.
 */
package xyz.amycute.powerchip;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.world.World;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.registries.IForgeRegistryEntry;
import org.patryk3211.powergrid.collections.PGRegistry;

/**
 * 1.12 stand-in for Power Chip's sequenced assembly (board -> deploy iron sheet -> press x2 -> deploy chip casing): a
 * circuit board carrying a schematic + an iron plate + a chip casing, shapeless, gives the chip (schematic kept). Create
 * Legacy+'s sequenced assembly re-creates the stack each step, so it can not carry the schematic along.
 */
public class ChipRecipe extends IForgeRegistryEntry.Impl<IRecipe> implements IRecipe {
    private static boolean isPlate(ItemStack s) {
        for(int id : OreDictionary.getOreIDs(s)) if("plateIron".equals(OreDictionary.getOreName(id))) return true;
        return false;
    }

    private ItemStack[] find(InventoryCrafting inv) {
        ItemStack board = ItemStack.EMPTY, plate = ItemStack.EMPTY, casing = ItemStack.EMPTY;
        for(int i = 0; i < inv.getSizeInventory(); i++) {
            ItemStack s = inv.getStackInSlot(i);
            if(s.isEmpty()) continue;
            if(s.getItem() == PGRegistry.item("circuit_board") && board.isEmpty()) board = s;
            else if(s.getItem() == PowerChips.CHIP_CASING && casing.isEmpty()) casing = s;
            else if(isPlate(s) && plate.isEmpty()) plate = s;
            else return null;
        }
        return board.isEmpty() || plate.isEmpty() || casing.isEmpty() ? null : new ItemStack[]{board, plate, casing};
    }

    @Override
    public boolean matches(InventoryCrafting inv, World world) {
        var f = find(inv);
        return f != null && ChipAssembly.convert(f[0], 1).ok();
    }

    @Override
    public ItemStack getCraftingResult(InventoryCrafting inv) {
        var f = find(inv);
        return f == null ? ItemStack.EMPTY : ChipAssembly.convert(f[0], 1).stack;
    }

    @Override
    public boolean canFit(int width, int height) { return width * height >= 3; }

    @Override
    public ItemStack getRecipeOutput() { return new ItemStack(PowerChips.CHIPS.get(8)); }

    @Override
    public boolean isDynamic() { return true; }
}
