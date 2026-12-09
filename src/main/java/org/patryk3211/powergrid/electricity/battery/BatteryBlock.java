/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.battery;

import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import org.patryk3211.powergrid.electricity.wire.powercord.IAcceptCord;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.NumberFormats;
import org.patryk3211.powergrid.utility.Unit;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Lead-acid battery: a voltage source whose voltage and internal resistance follow the charge (11.5..12.7 V). Like upstream
 * it has no wire terminals of its own: connect it with a device connector or a power cord. Touching batteries
 * merge into one multiblock with summed capacity (see BatteryBlockEntity).
 */
public class BatteryBlock extends AbstractBatteryBlock implements IAcceptCord, org.patryk3211.powergrid.electricity.deviceconnector.IAcceptConnector {
    protected final BatterySpec spec;

    public BatteryBlock(BatterySpec spec) {
        super(Material.IRON);
        this.spec = spec;
        setSoundType(SoundType.METAL);
        setHardness(3f);
        tile(BatteryBlockEntity::new);
    }

    @Override
    public BatterySpec getSpec() {
        return spec;
    }

    @Override
    public boolean isOpaqueCube(net.minecraft.block.state.IBlockState state) { return true; }

    @Override
    public boolean isFullCube(net.minecraft.block.state.IBlockState state) { return true; }

    @Override
    public boolean isPolarized() {
        return true;
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        float maxCharge = spec.getMaxCharge();
        float charge;
        if(!stack.hasTagCompound() || !stack.getTagCompound().hasKey("Energy")) {
            charge = spec.getInitialCharge() / maxCharge;
        } else {
            charge = (float) (stack.getTagCompound().getDouble("Energy") / maxCharge);
        }
        tooltip.add(TextFormatting.GRAY + Lang.translate("tooltip.voltage.max").string() + " " + TextFormatting.GOLD
                + NumberFormats.formatPrecise(spec.calculateVoltage(1)) + " " + Unit.VOLTAGE.string());
        tooltip.add(TextFormatting.GRAY + Lang.translate("tooltip.charge.current").string());
        tooltip.add(TextFormatting.AQUA + " " + NumberFormats.formatConstant(charge * 100) + "%");
        tooltip.add(TextFormatting.GRAY + Lang.translate("tooltip.capacity").string());
        tooltip.add(TextFormatting.GREEN + " " + NumberFormats.formatConstant(maxCharge / 3600) + " " + Unit.ENERGY.string());
    }

    @Override
    public void neighborChanged(net.minecraft.block.state.IBlockState state, World world, net.minecraft.util.math.BlockPos pos, net.minecraft.block.Block blockIn, net.minecraft.util.math.BlockPos fromPos) {
        super.neighborChanged(state, world, pos, blockIn, fromPos);
        if(world.getTileEntity(pos) instanceof BatteryBlockEntity b)
            b.onNeighborChanged();
    }
}
