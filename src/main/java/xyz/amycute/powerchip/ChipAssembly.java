/*
 * Create: Power Chip by AmeliaCute (MIT) - ported to Minecraft 1.12.2 for Create: Power Grid Legacy.
 */
package xyz.amycute.powerchip;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraftforge.common.util.Constants;
import org.patryk3211.powergrid.circuits.schematic.CircuitSchematic;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;

import javax.annotation.Nullable;
import java.util.Locale;

/** Turning a board's schematic into a chip item (checks: has IO pins, known size, depth <= 5, power budget). */
public final class ChipAssembly {
    private ChipAssembly() {}

    public enum Failure {
        NONE, NOT_A_BOARD, EMPTY_BOARD, NO_SCHEMATIC, INVALID_SCHEMATIC, NO_PINS, UNKNOWN_SIZE, TOO_DEEP, TOO_MUCH_POWER, ALREADY_COMPILED;
        public String key() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final class Result {
        public final ItemStack stack;
        public final Failure failure;
        Result(ItemStack stack, Failure failure) { this.stack = stack; this.failure = failure; }
        public boolean ok() { return failure == Failure.NONE; }
    }

    private static Result fail(Failure f) { return new Result(ItemStack.EMPTY, f); }

    /** the schematic of a board / chip item ("Schematic" tag) */
    @Nullable
    public static NBTTagCompound schematicOf(ItemStack stack) {
        if(stack.isEmpty() || !stack.hasTagCompound()) return null;
        NBTTagCompound tag = stack.getTagCompound();
        if(!tag.hasKey(PowerChips.NBT_SCHEMATIC, Constants.NBT.TAG_COMPOUND)) return null;
        return tag.getCompoundTag(PowerChips.NBT_SCHEMATIC).copy();
    }

    public static Result convert(ItemStack input, int count) {
        return fromSchematic(schematicOf(input), count);
    }

    public static Result fromSchematic(@Nullable NBTTagCompound schematicTag, int count) {
        if(schematicTag == null || schematicTag.isEmpty()) return fail(Failure.NO_SCHEMATIC);
        CircuitSchematic schematic = CircuitSchematic.fromNbt(schematicTag);
        if(schematic == null) return fail(Failure.INVALID_SCHEMATIC);
        int size = -1;
        String name = null;
        for(PlacedComponent placed : schematic.components()) {
            if(size < 0 && placed.component instanceof IOPinComponent)
                size = placed.get(IOPinComponent.PIN_COUNT);
            else if(name == null && placed.component instanceof ChipNameComponent) {
                String candidate = ChipNameComponent.nameof(placed);
                if(!candidate.isEmpty()) name = candidate;
            }
        }
        if(size < 0) return fail(Failure.NO_PINS);
        Item item = PowerChips.CHIPS.get(size);
        if(item == null) return fail(Failure.UNKNOWN_SIZE);
        if(ChipComponent.exceedsMaxDepth(schematicTag)) return fail(Failure.TOO_DEEP);
        if(ChipComponent.exceedsMaxPower(schematicTag, size)) return fail(Failure.TOO_MUCH_POWER);

        ItemStack out = new ItemStack(item, count);
        NBTTagCompound data = new NBTTagCompound();
        data.setTag(PowerChips.NBT_SCHEMATIC, schematicTag);
        NBTTagCompound display = new NBTTagCompound();
        display.setString("Name", "§r" + (name != null ? name : "CHIP"));
        NBTTagList lore = new NBTTagList();
        lore.appendTag(new NBTTagString("§8" + size + " Pins"));
        display.setTag("Lore", lore);
        data.setTag("display", display);
        out.setTagCompound(data);
        return new Result(out, Failure.NONE);
    }
}
