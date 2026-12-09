package org.patryk3211.powergrid.client.groups;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import nl.melonstudios.create.tesr.TESRKineticBase;
import org.patryk3211.powergrid.client.PGClient;
import org.patryk3211.powergrid.client.PGRender;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.collections.ModdedSoundEvents;
import org.patryk3211.powergrid.collections.PGRegistry;
import org.patryk3211.powergrid.kinetics.generator.clutch.GeneratorClutchBlock;
import org.patryk3211.powergrid.kinetics.generator.clutch.GeneratorClutchBlockEntity;
import org.patryk3211.powergrid.kinetics.generator.inductionrotor.CommutatorBlock;
import org.patryk3211.powergrid.kinetics.generator.inductionrotor.CommutatorBlockEntity;
import org.patryk3211.powergrid.kinetics.generator.inductionrotor.InductionRotorBlock;
import org.patryk3211.powergrid.kinetics.generator.inductionrotor.InductionRotorBlockEntity;
import org.patryk3211.powergrid.kinetics.generator.inductionrotor.LargeInductionRotorBlockEntity;
import org.patryk3211.powergrid.kinetics.generator.rotor.AbstractRotorBlock;
import org.patryk3211.powergrid.kinetics.generator.rotor.RotorBehaviour;
import org.patryk3211.powergrid.kinetics.generator.rotor.RotorBlockEntity;
import org.patryk3211.powergrid.kinetics.motor.ConstantSpeedMotorBlockEntity;
import org.patryk3211.powergrid.kinetics.motor.ElectricMotorBlock;
import org.patryk3211.powergrid.kinetics.motor.ElectricMotorBlockEntity;
import org.patryk3211.powergrid.kinetics.punchcard.PunchCardItem;
import org.patryk3211.powergrid.kinetics.punchcard.PunchCardReaderBlock;
import org.patryk3211.powergrid.kinetics.punchcard.PunchCardReaderBlockEntity;
import org.patryk3211.powergrid.kinetics.punchcard.PunchCardScreen;
import org.patryk3211.powergrid.kinetics.servo.ServoBlockEntity;
import org.patryk3211.powergrid.utility.Mth;

/** client side of the Kinetics group: spinning shafts / rotors / commutator / clutch, generator sound, punch card screen */
@SideOnly(Side.CLIENT)
public final class KineticsClient {
    private KineticsClient() {}

    public static void preInit() {
        PGRender.partial("induction_rotor", "powergrid:block/generator/induction_rotor");
        PGRender.partial("large_induction_rotor", "powergrid:block/generator/large_induction_rotor");
        PGRender.partial("commutator_shaft", "powergrid:block/generator/commutator_shaft");
        PGRender.partial("commutator_brush", "powergrid:block/generator/commutator_brush");
        PGRender.partial("vertical_commutator_brush", "powergrid:block/generator/vertical_commutator_brush");
        PGRender.partial("clutch_shaft", "powergrid:block/generator/clutch_shaft");
        PGRender.partial("punch_card", "powergrid:block/punch_card_reader/card");
        PGClient.TESR_ONLY.add(PGRegistry.block("generator_induction_rotor"));
        PGClient.TESR_ONLY.add(PGRegistry.block("generator_large_induction_rotor"));
        RotorBehaviour.SOUND_STARTER = r -> Minecraft.getMinecraft().getSoundHandler().playSound(new RotorSound(r));
        PunchCardItem.OPEN_SCREEN = hand -> Minecraft.getMinecraft().displayGuiScreen(new PunchCardScreen(Minecraft.getMinecraft().player.getHeldItem(hand)));
    }

    public static void init() {
        ClientRegistry.bindTileEntitySpecialRenderer(ElectricMotorBlockEntity.class, new MotorRender<>());
        ClientRegistry.bindTileEntitySpecialRenderer(ConstantSpeedMotorBlockEntity.class, new MotorRender<>());
        ClientRegistry.bindTileEntitySpecialRenderer(ServoBlockEntity.class, new MotorRender<>());
        ClientRegistry.bindTileEntitySpecialRenderer(GeneratorClutchBlockEntity.class, new ClutchRender());
        ClientRegistry.bindTileEntitySpecialRenderer(PunchCardReaderBlockEntity.class, new ReaderRender());
        RotorRender rotor = new RotorRender();
        ClientRegistry.bindTileEntitySpecialRenderer(InductionRotorBlockEntity.class, rotor);
        ClientRegistry.bindTileEntitySpecialRenderer(LargeInductionRotorBlockEntity.class, rotor);
        ClientRegistry.bindTileEntitySpecialRenderer(CommutatorBlockEntity.class, rotor);
    }

    /** rotate a model authored facing SOUTH (Create partialFacing convention) so it faces f */
    static void faceFromSouth(EnumFacing f) {
        GlStateManager.translate(.5, .5, .5);
        switch(f) {
            case NORTH: GlStateManager.rotate(180, 0, 1, 0); break;
            case EAST: GlStateManager.rotate(90, 0, 1, 0); break;
            case WEST: GlStateManager.rotate(-90, 0, 1, 0); break;
            case UP: GlStateManager.rotate(-90, 1, 0, 0); break;
            case DOWN: GlStateManager.rotate(90, 1, 0, 0); break;
            default: break;
        }
        GlStateManager.translate(-.5, -.5, -.5);
    }

    static float rotorAngle(RotorBehaviour b, float pt) {
        return b.getAngle() + b.getAngularVelocity() * 0.3f * pt;
    }

    static final class MotorRender<T extends nl.melonstudios.create.tileentity.TileEntityKinetic> extends TESRKineticBase<T> {
        @Override
        protected void render(T te, float pt, float alpha) {
            var s = te.getWorld().getBlockState(te.getPos());
            if(s.getBlock() instanceof ElectricMotorBlock)
                spinHalfShaft(te, te.getSpeed(), s.getValue(ElectricMotorBlock.FACING), pt);
        }
    }

    static final class ReaderRender extends TESRKineticBase<PunchCardReaderBlockEntity> {
        @Override
        protected void render(PunchCardReaderBlockEntity te, float pt, float alpha) {
            var s = te.getWorld().getBlockState(te.getPos());
            if(!(s.getBlock() instanceof PunchCardReaderBlock)) return;
            var facing = s.getValue(PunchCardReaderBlock.HORIZONTAL_FACING);
            spinShaft(te, pt, facing.rotateY().getAxis());
            if(!te.currentItem().isEmpty()) {
                GlStateManager.pushMatrix();
                PGRender.rotateCentered(0, PGRender.yRotOf(facing.getOpposite()));
                float a = te.prevAngle + (te.angle - te.prevAngle) * pt;
                GlStateManager.translate(0, a / 16f * 0.6f, 0);
                PGRender.draw("punch_card", te.getWorld(), te.getPos());
                GlStateManager.popMatrix();
                rebindTex();
            }
        }
    }

    static final class ClutchRender extends TESRKineticBase<GeneratorClutchBlockEntity> {
        @Override
        protected void render(GeneratorClutchBlockEntity te, float pt, float alpha) {
            var s = te.getWorld().getBlockState(te.getPos());
            if(!(s.getBlock() instanceof GeneratorClutchBlock)) return;
            var facing = s.getValue(GeneratorClutchBlock.FACING);
            spinHalfShaft(te, te.getSpeed(), facing, pt);
            var rotor = te.getBehaviour(RotorBehaviour.TYPE);
            if(rotor == null) return;
            GlStateManager.pushMatrix();
            var axis = facing.getAxis();
            PGRender.rotateCentered(rotorAngle(rotor, pt), axis);
            faceFromSouth(facing.getOpposite());
            PGRender.draw("clutch_shaft", te.getWorld(), te.getPos());
            GlStateManager.popMatrix();
            rebindTex();
        }
    }

    static final class RotorRender extends TileEntitySpecialRenderer<RotorBlockEntity> {
        @Override
        public void render(RotorBlockEntity te, double x, double y, double z, float pt, int destroyStage, float alpha) {
            var world = te.getWorld();
            var s = world.getBlockState(te.getPos());
            if(!(s.getBlock() instanceof AbstractRotorBlock rb)) return;
            var rotor = te.getBehaviour(RotorBehaviour.TYPE);
            if(rotor == null) return;
            float angle = rotorAngle(rotor, pt);
            EnumFacing.Axis axis = rb.getAssemblyRotationAxis(s);
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y, z);
            if(s.getBlock() instanceof CommutatorBlock cb) {
                GlStateManager.pushMatrix();
                PGRender.rotateCentered(angle, axis);
                faceFromSouth(EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, axis));
                PGRender.draw("commutator_shaft", world, te.getPos());
                GlStateManager.popMatrix();
                double rad = Math.toRadians(angle) * 2;
                float off = (float) (Math.sin(rad) * Math.sin(rad) / 16f);
                if(cb.vertical) {
                    var facing = s.getValue(CommutatorBlock.HORIZONTAL_FACING);
                    if(!s.getValue(CommutatorBlock.UP)) facing = facing.getOpposite();
                    for(int i = 0; i < 2; i++) {
                        GlStateManager.pushMatrix();
                        faceFromSouth(facing);
                        if(i == 1) PGRender.rotateCentered(180, EnumFacing.Axis.Z);
                        GlStateManager.translate(-off, 0, 0);
                        PGRender.draw("vertical_commutator_brush", world, te.getPos());
                        GlStateManager.popMatrix();
                    }
                } else {
                    var facing = EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, axis);
                    for(EnumFacing f : new EnumFacing[]{facing, facing.getOpposite()}) {
                        GlStateManager.pushMatrix();
                        faceFromSouth(f);
                        GlStateManager.translate(-off, 0, 0);
                        PGRender.draw("commutator_brush", world, te.getPos());
                        GlStateManager.popMatrix();
                    }
                }
            } else if(s.getBlock() instanceof InductionRotorBlock ib) {
                PGRender.rotateCentered(angle, axis);
                // blockstate rotation of the upstream variant
                if(axis == EnumFacing.Axis.X) PGRender.rotateCentered(0, -90);
                else if(axis == EnumFacing.Axis.Y) PGRender.rotateCentered(90, 0);
                PGRender.draw(ib.large ? "large_induction_rotor" : "induction_rotor", world, te.getPos());
            }
            GlStateManager.popMatrix();
        }

        @Override
        public boolean isGlobalRenderer(RotorBlockEntity te) {
            return te instanceof LargeInductionRotorBlockEntity;
        }
    }

    /** upstream RotorSoundInstance: generator hum, louder and higher with speed, at the nearest segment */
    static final class RotorSound extends MovingSound {
        private final RotorBehaviour behaviour;

        RotorSound(RotorBehaviour behaviour) {
            super(ModdedSoundEvents.GENERATOR.getMainEvent(), SoundCategory.AMBIENT);
            this.behaviour = behaviour;
            var p = behaviour.getPos();
            this.xPosF = p.getX() + .5f;
            this.yPosF = p.getY() + .5f;
            this.zPosF = p.getZ() + .5f;
            this.repeat = true;
            this.repeatDelay = 0;
            this.volume = 0.01f;
        }

        @Override
        public void update() {
            if(behaviour.blockEntity.self().isInvalid() || !behaviour.isController()) {
                donePlaying = true;
                return;
            }
            var velocity = Math.abs(behaviour.getAngularVelocity());
            if(velocity < 32) {
                donePlaying = true;
                return;
            }
            this.volume = Mth.clamp(velocity / 128 * ModdedConfigs.client().generatorSoundMultiplier.getF(), 0, 1);
            this.pitch = Mth.clamp(velocity / (RotorBehaviour.getMaxRotationSpeed() / 2f), 0.5f, 2f);
        }
    }
}
