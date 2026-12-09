package org.patryk3211.powergrid.client.lights;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.util.SoundCategory;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.collections.ModdedSoundEvents;
import org.patryk3211.powergrid.electricity.bell.AlarmBellBlockEntity;

/** upstream AlarmBellSoundInstance + AlarmBellBlockEntity#tickAudio */
@SideOnly(Side.CLIENT)
public class AlarmBellSound extends MovingSound {
    private final AlarmBellBlockEntity be;

    private AlarmBellSound(AlarmBellBlockEntity be) {
        super(ModdedSoundEvents.ALARM_BELL.getMainEvent(), SoundCategory.BLOCKS);
        this.be = be;
        this.xPosF = be.getPos().getX() + .5f;
        this.yPosF = be.getPos().getY() + .5f;
        this.zPosF = be.getPos().getZ() + .5f;
        this.attenuationType = AttenuationType.LINEAR;
        this.repeat = true;
        this.repeatDelay = 0;
        this.volume = be.getVolume();
        this.pitch = be.getPitch();
    }

    @Override
    public void update() {
        if(be.isInvalid() || be.getVolume() == 0) {
            donePlaying = true;
            return;
        }
        volume = Math.min(1, be.getVolume());
        pitch = be.getPitch();
    }

    public static void tickAudio(AlarmBellBlockEntity be) {
        var mc = Minecraft.getMinecraft();
        if(be.getVolume() > 0 && !be.hasSoundInstance) {
            mc.getSoundHandler().playSound(new AlarmBellSound(be));
            be.hasSoundInstance = true;
        } else if(be.getVolume() == 0 && be.hasSoundInstance) {
            var p = be.getPos();
            mc.getSoundHandler().playSound(new PositionedSoundRecord(ModdedSoundEvents.ALARM_BELL_END.getMainEvent(), SoundCategory.BLOCKS,
                    Math.min(1, be.prevVolume), be.prevPitch, p.getX() + .5f, p.getY() + .5f, p.getZ() + .5f));
            be.hasSoundInstance = false;
        }
        be.prevVolume = be.getVolume();
        be.prevPitch = be.getPitch();
    }
}
