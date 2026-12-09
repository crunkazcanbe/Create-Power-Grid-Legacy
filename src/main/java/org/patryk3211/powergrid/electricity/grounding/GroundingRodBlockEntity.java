/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.grounding;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.oredict.OreDictionary;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;

import java.util.ArrayList;
import java.util.HashSet;

public class GroundingRodBlockEntity extends ElectricBlockEntity {
    private static final float DANGER_POTENTIAL = 48;
    private SwitchedWire wire;
    private int groundCount;
    private int conductiveCount;
    private int damageTickCounter;
    private int lazy;

    private static int minBlocks() {
        return ModdedConfigs.server().electricity.groundingMinimumBlocks.get();
    }

    /** upstream tag powergrid:conductive_ground: copper / iron / gold / brass blocks, bars, Create copper tiles + shingles */
    static boolean conductive(IBlockState state) {
        var b = state.getBlock();
        if(b == Blocks.IRON_BLOCK || b == Blocks.GOLD_BLOCK || b == Blocks.IRON_BARS)
            return true;
        var id = b.getRegistryName();
        if(id != null && id.getNamespace().equals("create") && (id.getPath().contains("copper") || id.getPath().contains("brass")))
            return true;
        var stack = new ItemStack(b, 1, b.damageDropped(state));
        if(stack.isEmpty())
            return false;
        for(int oid : OreDictionary.getOreIDs(stack)) {
            String n = OreDictionary.getOreName(oid);
            if(n.equals("blockCopper") || n.equals("blockBrass") || n.equals("blockIron") || n.equals("blockGold"))
                return true;
        }
        return false;
    }

    private void scan(BlockPos start) {
        var scanned = new HashSet<BlockPos>();
        var queue = new ArrayList<BlockPos>();
        queue.add(start);
        while(!queue.isEmpty()) {
            var checkPos = queue.remove(0);
            if(!scanned.add(checkPos))
                continue;
            var state = world.getBlockState(checkPos);
            if(conductive(state)) {
                ++conductiveCount;
            } else if(groundCount >= minBlocks()) {
                // Avoid running the test below
                continue;
            } else if(state.isNormalCube()) {
                // Stop scanning normal blocks if the threshold has been reached
                if(++groundCount >= minBlocks())
                    continue;
            }
            for(var dir : EnumFacing.values()) {
                var nextPos = checkPos.offset(dir);
                if(scanned.contains(nextPos))
                    continue;
                // Limit search to 10 blocks away from starting position (about 1000 blocks checked).
                int manhattan = Math.abs(nextPos.getX() - start.getX()) + Math.abs(nextPos.getY() - start.getY()) + Math.abs(nextPos.getZ() - start.getZ());
                if(manhattan < 10 && world.isBlockLoaded(nextPos) && !world.isAirBlock(nextPos))
                    queue.add(nextPos);
            }
            if(conductiveCount >= ModdedConfigs.server().electricity.groundingMaximumBlocks.get() && groundCount >= minBlocks())
                break;
        }
    }

    private void lazyScan() {
        var prevConductiveCount = conductiveCount;
        groundCount = 0;
        conductiveCount = 0;
        scan(pos.down());
        var prevState = wire.getState();
        if(groundCount < minBlocks()) {
            wire.setState(false);
        } else {
            var highR = ModdedConfigs.server().electricity.groundingHighestResistance.getF();
            var lowR = ModdedConfigs.server().electricity.groundingLowestResistance.getF();
            int maxBlocks = ModdedConfigs.server().electricity.groundingMaximumBlocks.get();
            var delta = (highR - lowR) / maxBlocks;
            var resistance = highR - delta * Math.min(conductiveCount, maxBlocks);
            wire.setResistance(resistance);
            wire.setState(true);
        }
        if(prevState != wire.getState() || prevConductiveCount != conductiveCount)
            notifyUpdate();
    }

    @Override
    public void tick() {
        super.tick();
        if(world.isRemote)
            return;
        if(lazy-- <= 0) {   // upstream lazy tick rate 20
            lazy = 20;
            lazyScan();
        }
        if(damageTickCounter++ >= 10) {
            damageTickCounter = 0;
            if(!wire.getState())
                return;
            var sourceDamage = Math.abs(wire.getResistance() * wire.current() / DANGER_POTENTIAL);
            if(sourceDamage < 1)
                return;
            var dangerRadius = Math.min(Math.abs(wire.getResistance() * wire.current() / (2 * Math.PI * DANGER_POTENTIAL)), 10);
            var blockRadius = (int) Math.round(dangerRadius);
            var bb = new AxisAlignedBB(pos.add(-blockRadius, -blockRadius, -blockRadius), pos.add(blockRadius + 1, blockRadius + 1, blockRadius + 1));
            var sqrDist = dangerRadius * dangerRadius;
            double cx = pos.getX() + .5, cy = pos.getY() + .5, cz = pos.getZ() + .5;
            var entities = world.getEntitiesWithinAABB(EntityLivingBase.class, bb, e -> e != null && e.getDistanceSq(cx, cy, cz) <= sqrDist && e.onGround);
            var source = new DamageSource("zap").setDamageBypassesArmor();
            for(var entity : entities) {
                double entityDistSqr = entity.getDistanceSq(cx, cy, cz);
                double entityDmg = sourceDamage / Math.max(entityDistSqr, 1);
                if(entityDmg >= 1)
                    entity.attackEntityFrom(source, (float) (sourceDamage / entityDmg));
            }
        }
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(1);
        wire = builder.connectSwitch(1, builder.terminalNode(0), null, false);
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        if(tag.hasKey("Resistance")) {
            var R = tag.getFloat("Resistance");
            wire.setState(false);
            wire.setResistance(Math.max(R, 1e-3f));
            wire.setState(R > 0);
        } else {
            wire.setState(false);
        }
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        if(wire.getState())
            tag.setFloat("Resistance", (float) wire.getResistance());
    }
}
