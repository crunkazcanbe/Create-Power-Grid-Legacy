package org.patryk3211.powergrid.general.deco;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;

/** conductive casing / copper plating (upstream CasingBlock; 1.12: plain cube, no connected textures) */
public class CasingBlock extends Block {
    public CasingBlock() {
        super(Material.IRON);
        setHardness(2f);
        setResistance(6f);
        setSoundType(SoundType.METAL);
        setHarvestLevel("pickaxe", 0);
    }
}
