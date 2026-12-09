package org.patryk3211.powergrid.circuits.circuitboard;

import net.minecraft.block.Block;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import org.patryk3211.powergrid.circuits.schematic.CircuitSchematic;
import org.patryk3211.powergrid.utility.Lang;

import javax.annotation.Nullable;
import java.util.List;

/** circuit board item: carries its schematic (+ component temperatures), shows the schematic name (upstream appendHoverText) */
public class CircuitBoardItem extends ItemBlock {
    public CircuitBoardItem(Block block) {
        super(block);
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        var schematic = CircuitSchematic.fromStack(stack);
        if(schematic != null && schematic.getName() != null)
            tooltip.add(Lang.translate("circuit_board.tooltip.schematic").text(schematic.getName()).style(TextFormatting.GRAY).string());
    }
}
