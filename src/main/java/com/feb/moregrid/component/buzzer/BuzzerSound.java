/*
 * Create: Power Components (formerly MoreGrid) by the MoreGrid contributors (https://github.com/W00PKER/CPG_MoreGrid, MIT) -
 * ported to Minecraft 1.12.2 as part of Create: Power Grid Legacy. See NOTICE.md / LICENSE-MIT-PowerComponents.md.
 * Port of BuzzerSoundInstance (1.12 MovingSound): looping, follows the synced loudness / pitch, stops at 0 or when the
 * board is gone.
 */
package com.feb.moregrid.component.buzzer;

import com.feb.moregrid.MoreGrid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.util.SoundCategory;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlockEntity;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;

@SideOnly(Side.CLIENT)
public class BuzzerSound extends MovingSound {
    private final PlacedComponent placed;

    public BuzzerSound(PlacedComponent placed) {
        super(MoreGrid.ANNUNCIATOR, SoundCategory.BLOCKS);
        this.placed = placed;
        var pos = placed.getPos();
        this.xPosF = pos.getX() + 0.5f;
        this.yPosF = pos.getY() + 0.5f;
        this.zPosF = pos.getZ() + 0.5f;
        this.attenuationType = ISound.AttenuationType.LINEAR;
        this.repeat = true;
        this.repeatDelay = 0;
        this.volume = Math.max(0.01f, placed.get(BuzzerComponent.LEVEL));
        this.pitch = placed.get(BuzzerComponent.PITCH);
    }

    @Override
    public void update() {
        var world = Minecraft.getMinecraft().world;
        float vol = placed.get(BuzzerComponent.LEVEL);
        if (vol <= 0 || world == null || !(world.getTileEntity(placed.getPos()) instanceof CircuitBoardBlockEntity board)
                || !board.getComponents(BuzzerComponent.class).contains(placed)) {
            donePlaying = true;
            return;
        }
        volume = vol;
        pitch = placed.get(BuzzerComponent.PITCH);
    }
}
