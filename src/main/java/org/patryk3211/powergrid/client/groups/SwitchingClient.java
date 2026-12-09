package org.patryk3211.powergrid.client.groups;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import nl.melonstudios.create.tesr.TESRKineticBase;
import org.patryk3211.powergrid.client.PGClient;
import org.patryk3211.powergrid.client.PGRender;
import org.patryk3211.powergrid.collections.PGRegistry;
import org.patryk3211.powergrid.electricity.electricswitch.HvBreakerBlock;
import org.patryk3211.powergrid.electricity.electricswitch.HvBreakerBlockEntity;
import org.patryk3211.powergrid.electricity.electricswitch.HvSwitchBlock;
import org.patryk3211.powergrid.electricity.electricswitch.HvSwitchBlockEntity;
import org.patryk3211.powergrid.electricity.transformer.NetherTransformerBlock;
import org.patryk3211.powergrid.kinetics.base.TunedBlock;
import org.patryk3211.powergrid.kinetics.base.TunedBlockEntity;
import org.patryk3211.powergrid.kinetics.rheostat.RheostatBlockEntity;
import org.patryk3211.powergrid.kinetics.variac.VariacBlockEntity;

/** client side of the Switching group: HV switch rod, HV breaker signals, rheostat / variac armature + their shafts */
@SideOnly(Side.CLIENT)
public final class SwitchingClient {
    private SwitchingClient() {}

    public static void preInit() {
        PGRender.partial("hv_switch_rod", "powergrid:block/switches/hv_switch_rod");
        PGRender.partial("hv_breaker_signal1", "powergrid:block/switches/hv_breaker_signal1");
        PGRender.partial("hv_breaker_signal2", "powergrid:block/switches/hv_breaker_signal2");
        PGRender.partial("variac_armature", "powergrid:block/variac/armature");
        // the nether transformer's top half is drawn by the bottom model (upstream RenderShape.INVISIBLE)
        PGClient.MODEL_OVERRIDES.put(PGRegistry.block("nether_transformer"), s -> s.getValue(NetherTransformerBlock.PART) >= 2
                ? new String[]{"_switching_empty", ""} : new String[]{"nether_transformer", PGClient.propString(s)});
    }

    public static void init() {
        ClientRegistry.bindTileEntitySpecialRenderer(HvSwitchBlockEntity.class, new HvSwitchRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(HvBreakerBlockEntity.class, new HvBreakerRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(RheostatBlockEntity.class, new TunedRenderer<>());
        ClientRegistry.bindTileEntitySpecialRenderer(VariacBlockEntity.class, new TunedRenderer<>());
    }

    /** Create AngleHelper.horizontalAngle */
    static float horizontalAngle(EnumFacing f) {
        float a = f.getHorizontalAngle();
        return f.getAxis() == EnumFacing.Axis.X ? -a : a;
    }

    static final class HvSwitchRenderer extends TESRKineticBase<HvSwitchBlockEntity> {
        @Override
        protected void render(HvSwitchBlockEntity te, float pt, float alpha) {
            var state = te.getWorld().getBlockState(te.getPos());
            if(!(state.getBlock() instanceof HvSwitchBlock)) return;
            var facing = state.getValue(HvSwitchBlock.HORIZONTAL_FACING);
            spinShaft(te, pt, facing.rotateY().getAxis());
            GlStateManager.pushMatrix();
            GlStateManager.translate(.5, .5, .5);
            GlStateManager.rotate(horizontalAngle(facing), 0, 1, 0);
            GlStateManager.rotate((1.0f - te.getRod(pt)) * -90f, 1, 0, 0);
            GlStateManager.translate(-.5, -.5, -.5);
            PGRender.draw("hv_switch_rod", te.getWorld(), te.getPos());
            GlStateManager.popMatrix();
        }
    }

    static final class HvBreakerRenderer extends TESRKineticBase<HvBreakerBlockEntity> {
        @Override
        protected void render(HvBreakerBlockEntity te, float pt, float alpha) {
            var state = te.getWorld().getBlockState(te.getPos());
            if(!(state.getBlock() instanceof HvBreakerBlock)) return;
            var facing = state.getValue(HvBreakerBlock.HORIZONTAL_FACING);
            spinShaft(te, pt, facing.rotateY().getAxis());
            for(int i = 0; i < 2; i++) {
                float x = i == 0 ? te.getStateLerp(pt) * 2 / 16f : (1 - te.getCharge(pt)) * 2 / 16f;
                GlStateManager.pushMatrix();
                GlStateManager.translate(.5, .5, .5);
                GlStateManager.rotate(horizontalAngle(facing), 0, 1, 0);
                GlStateManager.translate(-.5, -.5, -.5);
                GlStateManager.translate(x, 0, 0);
                PGRender.draw(i == 0 ? "hv_breaker_signal1" : "hv_breaker_signal2", te.getWorld(), te.getPos());
                GlStateManager.popMatrix();
            }
        }
    }

    static final class TunedRenderer<T extends TunedBlockEntity> extends TESRKineticBase<T> {
        @Override
        protected void render(T te, float pt, float alpha) {
            var state = te.getWorld().getBlockState(te.getPos());
            if(!(state.getBlock() instanceof TunedBlock)) return;
            if(state.getValue(TunedBlock.BASE))
                spinHalfShaft(te, te.getSpeed(), EnumFacing.UP, pt);
            else
                spinShaft(te, pt, EnumFacing.Axis.Y);
            var facing = state.getValue(TunedBlock.HORIZONTAL_FACING).getOpposite();
            float angle = te.arm.getValue(pt) * 315f;   // 1.75 pi rad
            GlStateManager.pushMatrix();
            GlStateManager.translate(.5, .5, .5);
            GlStateManager.rotate(angle, 0, 1, 0);
            GlStateManager.rotate(horizontalAngle(facing), 0, 1, 0);
            GlStateManager.translate(-.5, -.5, -.5);
            PGRender.draw("variac_armature", te.getWorld(), te.getPos());
            GlStateManager.popMatrix();
        }
    }

    /** transformer winding: number of turns (upstream TransformerWindingScreen value board) */
    public static void openWinding(int maxTurns, EnumHand hand, int current, int primaryTurns) {
        Minecraft.getMinecraft().displayGuiScreen(new TransformerWindingScreen(maxTurns, hand, current, primaryTurns));
    }
}
