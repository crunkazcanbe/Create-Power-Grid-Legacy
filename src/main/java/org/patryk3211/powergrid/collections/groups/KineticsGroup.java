package org.patryk3211.powergrid.collections.groups;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import nl.melonstudios.create.event.RegisterStressValuesEvent;
import org.patryk3211.powergrid.collections.PGRegistry;
import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.electricity.pump.ElectricPumpBlock;
import org.patryk3211.powergrid.electricity.pump.ElectricPumpBlockEntity;
import org.patryk3211.powergrid.kinetics.generator.clutch.GeneratorClutchBlock;
import org.patryk3211.powergrid.kinetics.generator.clutch.GeneratorClutchBlockEntity;
import org.patryk3211.powergrid.kinetics.generator.housing.GeneratorHousing;
import org.patryk3211.powergrid.kinetics.generator.inductionrotor.CommutatorBlock;
import org.patryk3211.powergrid.kinetics.generator.inductionrotor.CommutatorBlockEntity;
import org.patryk3211.powergrid.kinetics.generator.inductionrotor.InductionRotorBlock;
import org.patryk3211.powergrid.kinetics.generator.inductionrotor.InductionRotorBlockEntity;
import org.patryk3211.powergrid.kinetics.generator.inductionrotor.LargeInductionRotorBlockEntity;
import org.patryk3211.powergrid.kinetics.generator.winding.WindingBlock;
import org.patryk3211.powergrid.kinetics.generator.winding.WindingBlockEntity;
import org.patryk3211.powergrid.kinetics.generator.winding.WindingItem;
import org.patryk3211.powergrid.kinetics.motor.ConstantSpeedMotorBlockEntity;
import org.patryk3211.powergrid.kinetics.motor.ElectricMotorBlock;
import org.patryk3211.powergrid.kinetics.motor.ElectricMotorBlockEntity;
import org.patryk3211.powergrid.kinetics.punchcard.PunchCardItem;
import org.patryk3211.powergrid.kinetics.punchcard.PunchCardReaderBlock;
import org.patryk3211.powergrid.kinetics.punchcard.PunchCardReaderBlockEntity;
import org.patryk3211.powergrid.kinetics.punchcard.SaveCardPacket;
import org.patryk3211.powergrid.kinetics.servo.ServoBlockEntity;
import org.patryk3211.powergrid.network.PGNet;

import java.util.Map;

/** registration of the Kinetics device group (generator, motors, servo, punch card, electric pump, materials) */
public final class KineticsGroup {
    private KineticsGroup() {}

    public static void init() {
        // ---- generator
        PGRegistry.block("generator_induction_rotor", new InductionRotorBlock(false));
        PGRegistry.block("generator_large_induction_rotor", new InductionRotorBlock(true));
        PGRegistry.tile(InductionRotorBlockEntity.class, "generator_induction_rotor");
        PGRegistry.tile(LargeInductionRotorBlockEntity.class, "generator_large_induction_rotor");
        BlockValues.resistance("generator_induction_rotor", 0.5);
        BlockValues.impact("generator_induction_rotor", 32);
        BlockValues.resistance("generator_large_induction_rotor", 1.0);
        BlockValues.impact("generator_large_induction_rotor", 128);

        PGRegistry.block("generator_commutator", new CommutatorBlock(false));
        PGRegistry.block("generator_vertical_commutator", new CommutatorBlock(true));
        PGRegistry.tile(CommutatorBlockEntity.class, "generator_commutator");
        BlockValues.impact("generator_commutator", 8);
        BlockValues.impact("generator_vertical_commutator", 8);

        PGRegistry.block("generator_clutch", new GeneratorClutchBlock());
        PGRegistry.tile(GeneratorClutchBlockEntity.class, "generator_clutch");
        BlockValues.impact("generator_clutch", 32);

        PGRegistry.block("generator_housing", new GeneratorHousing(false));
        PGRegistry.block("vertical_generator_housing", new GeneratorHousing(true));

        PGRegistry.block("winding", new WindingBlock(), false);
        PGRegistry.tile(WindingBlockEntity.class, "winding");
        BlockValues.resistance("winding", 7.5);
        BlockValues.maxPower("winding", 200, 1.5f);
        PGRegistry.item("copper_coil", new WindingItem());

        // ---- motors
        PGRegistry.block("electric_motor", new ElectricMotorBlock(ElectricMotorBlock.Kind.MOTOR));
        PGRegistry.tile(ElectricMotorBlockEntity.class, "electric_motor");
        BlockValues.capacity("electric_motor", 64);
        BlockValues.resistance("electric_motor", 25.6);
        PGRegistry.block("constant_speed_motor", new ElectricMotorBlock(ElectricMotorBlock.Kind.CONSTANT));
        PGRegistry.tile(ConstantSpeedMotorBlockEntity.class, "constant_speed_motor");
        BlockValues.capacity("constant_speed_motor", 64);
        BlockValues.resistance("constant_speed_motor", 25.6);
        PGRegistry.block("servo", new ElectricMotorBlock(ElectricMotorBlock.Kind.SERVO));
        PGRegistry.tile(ServoBlockEntity.class, "servo");
        BlockValues.capacity("servo", 32);
        BlockValues.resistances("servo", "on", 12.8, "idle", 64);

        // ---- punch card
        PGRegistry.block("punch_card_reader", new PunchCardReaderBlock());
        PGRegistry.tile(PunchCardReaderBlockEntity.class, "punch_card_reader");
        BlockValues.impact("punch_card_reader", 2);
        BlockValues.resistance("punch_card_reader", 1);
        BlockValues.maxPower("punch_card_reader", 10, 0.2f);
        PGRegistry.item("punch_card", new PunchCardItem());
        PGNet.add(SaveCardPacket.Handler.class, SaveCardPacket.class, Side.SERVER);

        // ---- electric pump
        PGRegistry.block("electric_pump", new ElectricPumpBlock());
        PGRegistry.tile(ElectricPumpBlockEntity.class, "electric_pump");
        BlockValues.resistance("electric_pump", 480);

        // ---- materials (crafting ingredients / sequenced assembly intermediates)
        for(String id : new String[]{"magnet", "resistive_coil", "electrical_gizmo", "zinc_sheet", "integrated_circuit",
                "incomplete_transformer_core", "incomplete_electrical_gizmo", "incomplete_battery", "incomplete_punch_card",
                "incomplete_bjt_npn", "incomplete_bjt_pnp", "incomplete_solar_panel"})
            PGRegistry.item(id, new Item());

        MinecraftForge.EVENT_BUS.register(KineticsGroup.class);
    }

    /** Create Legacy+ stress impact / capacity of every Power Grid block (all groups' BlockValues entries) */
    @SubscribeEvent
    public static void stress(RegisterStressValuesEvent e) {
        for(Map.Entry<String, Double> en : BlockValues.IMPACT.entrySet()) {
            Block b = PGRegistry.block(en.getKey());
            if(b != null) e.registerStress(b, en.getValue().floatValue());
        }
        for(Map.Entry<String, Double> en : BlockValues.CAPACITY.entrySet()) {
            Block b = PGRegistry.block(en.getKey());
            if(b != null) e.registerCapacity(b, en.getValue().floatValue());
        }
    }
}
