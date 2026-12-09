package org.patryk3211.powergrid.collections.groups;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraftforge.fml.relauncher.Side;
import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.electricity.carbonpile.*;
import org.patryk3211.powergrid.electricity.contactor.*;
import org.patryk3211.powergrid.electricity.deviceconnector.*;
import org.patryk3211.powergrid.electricity.electricswitch.*;
import org.patryk3211.powergrid.electricity.fuse.*;
import org.patryk3211.powergrid.electricity.grounding.*;
import org.patryk3211.powergrid.electricity.redstoneconverter.*;
import org.patryk3211.powergrid.electricity.socket.*;
import org.patryk3211.powergrid.electricity.transformer.*;
import org.patryk3211.powergrid.kinetics.rheostat.*;
import org.patryk3211.powergrid.kinetics.variac.*;
import org.patryk3211.powergrid.network.PGNet;

import static org.patryk3211.powergrid.collections.PGRegistry.block;
import static org.patryk3211.powergrid.collections.PGRegistry.tile;

/** registration of the switching / protection / transformer group (upstream ids and per-block values) */
public final class SwitchingGroup {
    private SwitchingGroup() {}

    public static void init() {
        // ---- switches
        block("lv_switch", new LvSwitchBlock(false));
        BlockValues.resistance("lv_switch", 0.15);
        BlockValues.maxPower("lv_switch", 38.4, 0.5f);
        block("lv_button", new LvSwitchBlock(true));
        BlockValues.resistance("lv_button", 0.15);
        BlockValues.maxPower("lv_button", 38.4, 0.5f);
        block("mv_switch", new MvSwitchBlock());
        BlockValues.resistance("mv_switch", 0.05);
        BlockValues.maxPower("mv_switch", 51.2, 1.0f);
        tile(SwitchBlockEntity.class, "switch");

        block("hv_switch", new HvSwitchBlock());
        BlockValues.impact("hv_switch", 2);
        BlockValues.resistance("hv_switch", 0.1);
        BlockValues.maxPower("hv_switch", 1000, 5.0f);
        tile(HvSwitchBlockEntity.class, "hv_switch");

        block("hv_breaker", new HvBreakerBlock());
        BlockValues.impact("hv_breaker", 2);
        BlockValues.resistance("hv_breaker", 0.1);
        BlockValues.maxPower("hv_breaker", 102.4, 2.0f);
        tile(HvBreakerBlockEntity.class, "hv_breaker");

        // ---- contactor, fuse
        block("contactor", new ContactorBlock());
        BlockValues.resistances("contactor", "coil", 12, "switch", 0.05);
        BlockValues.maxPower("contactor", 252.8, 2.0f);
        tile(ContactorBlockEntity.class, "contactor");

        block("fuse_holder", new FuseHolderBlock());
        BlockValues.resistance("fuse_holder", 0.2);
        tile(FuseHolderBlockEntity.class, "fuse_holder");

        // ---- shaft-tuned
        block("rheostat", new RheostatBlock());
        BlockValues.impact("rheostat", 0);
        BlockValues.maxPower("rheostat", 1000, 4.0f);
        tile(RheostatBlockEntity.class, "rheostat");

        block("variac", new VariacBlock());
        BlockValues.impact("variac", 0);
        BlockValues.maxPower("variac", 1000, 4.0f);
        tile(VariacBlockEntity.class, "variac");

        // ---- carbon pile
        block("carbon_pile_coil", new CarbonPileCoilBlock());
        BlockValues.resistance("carbon_pile_coil", 50);
        BlockValues.maxPower("carbon_pile_coil", 100, 2.0f);
        tile(CarbonPileCoilBlockEntity.class, "carbon_pile_coil");
        block("carbon_pile", new CarbonPileBlock(), false);
        BlockValues.resistance("carbon_pile", 20);
        BlockValues.maxPower("carbon_pile", 1000, 2.0f);
        tile(CarbonPileBlockEntity.class, "carbon_pile");

        // ---- redstone converter, grounding
        block("redstone_converter", new RedstoneConverterBlock());
        BlockValues.resistances("redstone_converter", "min", 5, "max", 1000);
        BlockValues.maxPower("redstone_converter", 50, 0.75f);
        tile(RedstoneConverterBlockEntity.class, "redstone_converter");

        block("grounding_rod", new GroundingRodBlock());
        tile(GroundingRodBlockEntity.class, "grounding_rod");

        // ---- transformers
        block("transformer_core", new TransformerCoreBlock());
        block("transformer_small", new TransformerSmallBlock(), false);
        BlockValues.maxPower("transformer_small", 1000, 4.0f);
        tile(TransformerSmallBlockEntity.class, "transformer_small");
        block("transformer_medium", new TransformerMediumBlock(), false);
        BlockValues.maxPower("transformer_medium", 4000, 16.0f);
        tile(TransformerMediumBlockEntity.class, "transformer_medium");
        block("nether_transformer", new NetherTransformerBlock(), false);
        BlockValues.maxPower("nether_transformer", 4000, 16.0f);
        tile(NetherTransformerBlockEntity.class, "nether_transformer");
        PGNet.add(TransformerWindingPacket.Handler.class, TransformerWindingPacket.class, Side.SERVER);

        // ---- connectors
        block("device_connector", new DeviceConnectorBlock());
        tile(DeviceConnectorBlockEntity.class, "device_connector");
        block("socket", new SocketBlock());
        tile(SocketBlockEntity.class, "socket");
    }
}
