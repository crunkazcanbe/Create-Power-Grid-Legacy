/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * the other side of a nether portal is found by searching the scaled position in the other dimension (Create's
 * PortalTrackProvider does not exist on 1.12).
 */
package org.patryk3211.powergrid.electricity.transformer;

import net.minecraft.block.Block;
import net.minecraft.block.BlockPortal;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import nl.melonstudios.create.kinetics.contraption.IWrenchable;
import org.patryk3211.powergrid.collections.PGRegistry;
import org.patryk3211.powergrid.utility.Lang;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Transformer core: wrench one core -> small transformer; a 2x2 wall of cores -> medium transformer; two cores stacked in
 * front of a nether portal -> nether transformer pair (one on each side of the portal, power crosses dimensions).
 */
public class TransformerCoreBlock extends Block implements IWrenchable {
    public TransformerCoreBlock() {
        super(Material.IRON);
        setHardness(3.0f);
        setResistance(6f);
        setHarvestLevel("pickaxe", 0);
    }

    private static void sendError(@Nullable EntityPlayer player, String key, Object... args) {
        if(player == null)
            return;
        player.sendMessage(Lang.translate("message.nether.transformer_fail").style(TextFormatting.GOLD).component());
        player.sendMessage(new TextComponentString(" - ").appendSibling(Lang.translate(key, args).style(TextFormatting.YELLOW).component()));
    }

    private boolean locate2x2(World level, BlockPos pos, EnumFacing dir, @Nullable EntityPlayer player) {
        int[] blockMask = new int[3 * 3];
        for(int x = -1; x <= 1; ++x) {
            for(int y = -1; y <= 1; ++y) {
                var oPos = pos.offset(dir, x).offset(EnumFacing.UP, y);
                var state = level.getBlockState(oPos);
                if(state.getBlock() == this) {
                    blockMask[(x + 1) + (y + 1) * 3] = 1;
                } else if(state.getBlock() == Blocks.PORTAL) {
                    blockMask[(x + 1) + (y + 1) * 3] = 2;
                }
            }
        }

        for(int x = -1; x < 1; ++x) {
            for(int y = -1; y < 1; ++y) {
                var i = x + 1;
                var j = y + 1;
                if(blockMask[i + j * 3] != 0 && blockMask[i + 1 + j * 3] != 0 && blockMask[i + (j + 1) * 3] != 0 && blockMask[i + 1 + (j + 1) * 3] != 0) {
                    if(blockMask[i + j * 3] == 2 && blockMask[i + (j + 1) * 3] == 2) {
                        if(!level.isRemote) {
                            var corePos = pos.offset(dir, i).up(j - 1);
                            netherTransform((WorldServer) level, corePos, dir.getOpposite(), player);
                        }
                        return true;
                    } else if(blockMask[i + 1 + j * 3] == 2 || blockMask[i + 1 + (j + 1) * 3] == 2) {
                        if(!level.isRemote) {
                            var corePos = pos.offset(dir, i - 1).up(j - 1);
                            netherTransform((WorldServer) level, corePos, dir, player);
                        }
                        return true;
                    } else {
                        // 2x2 section of transformer core found.
                        if(!level.isRemote) {
                            var medium = PGRegistry.block("transformer_medium");
                            var state = medium.getDefaultState().withProperty(TransformerMediumBlock.HORIZONTAL_AXIS, dir.getAxis());
                            var base = pos.offset(dir, x).offset(EnumFacing.UP, y);
                            // set all four first without updates so the parts don't see each other missing
                            level.setBlockState(base, state.withProperty(TransformerMediumBlock.PART, 0), 2);
                            level.setBlockState(base.offset(dir), state.withProperty(TransformerMediumBlock.PART, 1), 2);
                            level.setBlockState(base.up(), state.withProperty(TransformerMediumBlock.PART, 2), 2);
                            level.setBlockState(base.offset(dir).up(), state.withProperty(TransformerMediumBlock.PART, 3), 2);
                            for(var p : new BlockPos[]{base, base.offset(dir), base.up(), base.offset(dir).up()})
                                level.notifyBlockUpdate(p, Blocks.AIR.getDefaultState(), level.getBlockState(p), 3);
                        }
                    }
                    return true;
                }
            }
        }
        return false;
    }

    /** the block in front of the matching portal in the other dimension, or null */
    @Nullable
    static Object[] otherSide(WorldServer level, BlockPos pos, EnumFacing dir) {
        int dim = level.provider.getDimension();
        int target = dim == -1 ? 0 : -1;
        if(dim != 0 && dim != -1)
            return null;
        WorldServer other = DimensionManager.getWorld(target);
        if(other == null) {
            DimensionManager.initDimension(target);
            other = DimensionManager.getWorld(target);
        }
        if(other == null)
            return null;
        double scale = dim == 0 ? 1 / 8.0 : 8.0;
        int tx = (int) Math.floor(pos.getX() * scale), tz = (int) Math.floor(pos.getZ() * scale);
        // ponytail: brute search +-16 blocks around the scaled point (vanilla searches 128); fine for linked portals
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for(int x = tx - 16; x <= tx + 16; x++)
            for(int z = tz - 16; z <= tz + 16; z++)
                for(int y = 1; y < other.getActualHeight(); y++) {
                    var p = new BlockPos(x, y, z);
                    if(other.getBlockState(p).getBlock() == Blocks.PORTAL && other.getBlockState(p.down()).getBlock() != Blocks.PORTAL) {
                        double d = p.distanceSq(tx, pos.getY(), tz);
                        if(d < bestD) { bestD = d; best = p; }
                    }
                }
        if(best == null)
            return null;
        // stand in front of the portal on the same side we came from when free, else the other side; dir = towards the portal
        var axis = other.getBlockState(best).getValue(BlockPortal.AXIS);
        var normalAxis = axis == EnumFacing.Axis.X ? EnumFacing.Axis.Z : EnumFacing.Axis.X;
        var away = EnumFacing.getFacingFromAxis(dir.getAxisDirection(), normalAxis).getOpposite();
        var otherPos = best.offset(away);
        if(!other.getBlockState(otherPos).getBlock().isReplaceable(other, otherPos) || !other.getBlockState(otherPos.up()).getBlock().isReplaceable(other, otherPos.up())) {
            away = away.getOpposite();
            otherPos = best.offset(away);
        }
        return new Object[]{other, otherPos, away.getOpposite()};
    }

    private void netherTransform(WorldServer level, BlockPos pos, EnumFacing dir, @Nullable EntityPlayer player) {
        var side = otherSide(level, pos, dir);
        if(side == null) {
            sendError(player, "message.nether.no_other_side");
            return;
        }
        var otherLevel = (WorldServer) side[0];
        var otherPos = (BlockPos) side[1];
        var otherDir = (EnumFacing) side[2];
        if(!otherLevel.getBlockState(otherPos).getBlock().isReplaceable(otherLevel, otherPos)) {
            sendError(player, "message.nether.blocked", otherPos.getX(), otherPos.getY(), otherPos.getZ());
            return;
        }
        if(!otherLevel.getBlockState(otherPos.up()).getBlock().isReplaceable(otherLevel, otherPos.up())) {
            sendError(player, "message.nether.blocked", otherPos.getX(), otherPos.getY() + 1, otherPos.getZ());
            return;
        }

        var nether = PGRegistry.block("nether_transformer");
        var setState = nether.getDefaultState().withProperty(NetherTransformerBlock.HORIZONTAL_AXIS, dir.getAxis());
        var otherSetState = nether.getDefaultState().withProperty(NetherTransformerBlock.HORIZONTAL_AXIS, otherDir.getAxis());
        if(dir.getAxisDirection() == EnumFacing.AxisDirection.POSITIVE) {
            level.setBlockState(pos, setState.withProperty(NetherTransformerBlock.PART, 0), 2);
            level.setBlockState(pos.up(), setState.withProperty(NetherTransformerBlock.PART, 2), 2);
        } else {
            level.setBlockState(pos, setState.withProperty(NetherTransformerBlock.PART, 1), 2);
            level.setBlockState(pos.up(), setState.withProperty(NetherTransformerBlock.PART, 3), 2);
        }
        if(otherDir.getAxisDirection() == EnumFacing.AxisDirection.POSITIVE) {
            otherLevel.setBlockState(otherPos, otherSetState.withProperty(NetherTransformerBlock.PART, 0), 2);
            otherLevel.setBlockState(otherPos.up(), otherSetState.withProperty(NetherTransformerBlock.PART, 2), 2);
        } else {
            otherLevel.setBlockState(otherPos, otherSetState.withProperty(NetherTransformerBlock.PART, 1), 2);
            otherLevel.setBlockState(otherPos.up(), otherSetState.withProperty(NetherTransformerBlock.PART, 3), 2);
        }
        var id = UUID.randomUUID();
        if(level.getTileEntity(pos.up()) instanceof NetherTransformerBlockEntity be1 &&
           otherLevel.getTileEntity(otherPos.up()) instanceof NetherTransformerBlockEntity be2) {
            be1.link(id, false);
            be2.link(id, true);
            for(var p : new BlockPos[]{pos, pos.up()}) level.notifyBlockUpdate(p, Blocks.AIR.getDefaultState(), level.getBlockState(p), 3);
            for(var p : new BlockPos[]{otherPos, otherPos.up()}) otherLevel.notifyBlockUpdate(p, Blocks.AIR.getDefaultState(), otherLevel.getBlockState(p), 3);
        } else {
            level.destroyBlock(pos, true);
            level.destroyBlock(pos.up(), true);
            otherLevel.destroyBlock(otherPos, false);
            otherLevel.destroyBlock(otherPos.up(), false);
        }
    }

    @Override
    public boolean onWrenched(World world, BlockPos pos, IBlockState state, EnumFacing side, float hitX, float hitY, float hitZ) {
        return wrench(world, pos, null, side);
    }

    public boolean wrench(World world, BlockPos pos, @Nullable EntityPlayer player, EnumFacing side) {
        if(!locate2x2(world, pos, EnumFacing.SOUTH, player) && !locate2x2(world, pos, EnumFacing.EAST, player)) {
            // 1x1 transformer
            if(!world.isRemote) {
                var axis = side.getAxis() == EnumFacing.Axis.Y ? EnumFacing.Axis.X : (side.getAxis() == EnumFacing.Axis.X ? EnumFacing.Axis.Z : EnumFacing.Axis.X);
                world.setBlockState(pos, PGRegistry.block("transformer_small").getDefaultState()
                        .withProperty(TransformerSmallBlock.HORIZONTAL_AXIS, axis), 3);
            }
        }
        return true;
    }
}
