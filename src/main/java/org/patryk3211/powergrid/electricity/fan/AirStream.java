package org.patryk3211.powergrid.electricity.fan;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.oredict.OreDictionary;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.electricity.heater.HeaterBlockEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * An air current (1.12 stand-in for Create's AirCurrent, same rules as Create Legacy+'s encased fan): pushes entities
 * along the stream and processes dropped items behind a catalyst. Power Grid's heating coil is a catalyst too
 * (upstream HeaterSmokingType / HeaterBlastingType: smoking = food only, blasting = any smelting, both 0.75x the time).
 */
public final class AirStream {
    public static final int MAX_RANGE = 20;
    public static final int PROCESS_TICKS = 80;
    private static final String KEY = "PowerGridFanTime", KIND = "PowerGridFanKind";

    public enum Kind { NONE, WASHING, SMELTING, HAUNTING, HEATER_SMOKING, HEATER_BLASTING }

    public int range;
    public Kind kind = Kind.NONE;
    public int catalystAt = -1;

    /** rescan the air column in front of {@code pos} along {@code facing} for {@code speed} (RPM-like, 256 = full) */
    public void scan(World world, BlockPos pos, EnumFacing facing, float speed) {
        int max = Math.max(2, Math.min(MAX_RANGE, Math.round(Math.abs(speed) / 256.0F * MAX_RANGE)));
        range = 0; kind = Kind.NONE; catalystAt = -1;
        for (int i = 1; i <= max; i++) {
            BlockPos p = pos.offset(facing, i);
            IBlockState s = world.getBlockState(p);
            if (kind == Kind.NONE) {
                Kind k = catalyst(world, s, p);
                if (k != Kind.NONE) { kind = k; catalystAt = i; range = i; continue; }
            }
            if (s.isFullCube() && s.isOpaqueCube()) break;
            range = i;
        }
    }

    public static Kind catalyst(World world, IBlockState s, BlockPos p) {
        TileEntity te = world.getTileEntity(p);
        if (te instanceof HeaterBlockEntity h) {
            return switch (h.getHeaterState()) {
                case SMOKING -> Kind.HEATER_SMOKING;
                case BLASTING -> Kind.HEATER_BLASTING;
                default -> Kind.NONE;
            };
        }
        if (s.getBlock() == Blocks.FIRE && world.getBlockState(p.down()).getBlock() == Blocks.SOUL_SAND) return Kind.HAUNTING;
        if (s.getBlock() instanceof nl.melonstudios.create.block.BlockBlazeBurner) {
            var v = s.getValue(nl.melonstudios.create.block.BlockBlazeBurner.VARIANT);
            if (v == nl.melonstudios.create.block.BlockBlazeBurner.Variant.SOUL_LIT) return Kind.HAUNTING;
            if (v != nl.melonstudios.create.block.BlockBlazeBurner.Variant.EMPTY && v != nl.melonstudios.create.block.BlockBlazeBurner.Variant.PASSIVE) return Kind.SMELTING;
        }
        Material m = s.getMaterial();
        if (m == Material.WATER) return Kind.WASHING;
        if (m == Material.LAVA || s.getBlock() == Blocks.FIRE || s.getBlock() == Blocks.MAGMA) return Kind.SMELTING;
        return Kind.NONE;
    }

    /** push entities + process items; call every tick while the fan turns */
    public void tick(World world, BlockPos pos, EnumFacing facing, float speed, boolean virtual) {
        if (range <= 0 || speed == 0) return;
        boolean blowing = speed > 0;
        BlockPos a = pos.offset(facing), b = pos.offset(facing, range);
        AxisAlignedBB air = new AxisAlignedBB(a).union(new AxisAlignedBB(b));
        double strength = MathHelper.clamp(Math.abs(speed) / 256.0, 0.05, 1.0) * 0.12;
        for (Entity e : world.getEntitiesWithinAABB(Entity.class, air)) {
            if (e instanceof EntityPlayer pl && (pl.isSpectator() || !world.isRemote)) continue;
            double dist = Math.abs((e.posX - pos.getX() - .5) * facing.getXOffset() + (e.posY - pos.getY() - .5) * facing.getYOffset()
                    + (e.posZ - pos.getZ() - .5) * facing.getZOffset());
            double falloff = 1.0 - Math.min(1.0, dist / (range + 1.0)) * 0.75;
            double push = strength * falloff * (blowing ? 1 : -1);
            e.motionX += facing.getXOffset() * push;
            e.motionY += facing.getYOffset() * push * (facing == EnumFacing.UP ? 1.4 : 1.0);
            e.motionZ += facing.getZOffset() * push;
            if (facing.getAxis() != EnumFacing.Axis.Y) e.motionY = Math.max(e.motionY, -0.08);
            e.fallDistance = 0;
            if (!world.isRemote) e.velocityChanged = true;
            if (e instanceof EntityItem item && kind != Kind.NONE && dist > catalystAt - 0.5) process(world, item, kind, speed);
        }
        if (world.isRemote && kind != Kind.NONE && world.rand.nextInt(4) == 0) {
            Random r = world.rand;
            double d = 1 + r.nextDouble() * range;
            EnumParticleTypes t = kind == Kind.WASHING ? EnumParticleTypes.WATER_SPLASH : kind == Kind.HEATER_SMOKING ? EnumParticleTypes.SMOKE_NORMAL : EnumParticleTypes.FLAME;
            world.spawnParticle(t, pos.getX() + .5 + facing.getXOffset() * d + (r.nextDouble() - .5) * .8, pos.getY() + .5 + facing.getYOffset() * d + (r.nextDouble() - .5) * .8,
                    pos.getZ() + .5 + facing.getZOffset() * d + (r.nextDouble() - .5) * .8, facing.getXOffset() * .05, facing.getYOffset() * .05, facing.getZOffset() * .05);
        }
    }

    public static void process(World world, EntityItem item, Kind kind, float speed) {
        if (world.isRemote || item.isDead) return;
        ItemStack stack = item.getItem();
        if (stack.isEmpty()) return;
        NBTTagCompound data = item.getEntityData();
        if (data.getInteger(KIND) != kind.ordinal()) { data.setInteger(KIND, kind.ordinal()); data.setInteger(KEY, 0); }
        if (results(stack, kind, world.rand, true).isEmpty()) return;
        int time = PROCESS_TICKS;
        if (kind == Kind.HEATER_SMOKING || kind == Kind.HEATER_BLASTING)
            time = (int) (time * ModdedConfigs.server().electricity.heaterFanProcessingSpeedMultiplier.get());
        int t = data.getInteger(KEY) + Math.max(1, (int) (Math.abs(speed) / 32));
        if (t < time) { data.setInteger(KEY, t); return; }
        data.removeTag(KEY);
        List<ItemStack> out = results(stack, kind, world.rand, false);
        item.setDead();
        for (ItemStack o : out) {
            while (!o.isEmpty()) {
                ItemStack part = o.splitStack(o.getMaxStackSize());
                EntityItem n = new EntityItem(world, item.posX, item.posY, item.posZ, part);
                n.motionX = item.motionX; n.motionY = item.motionY; n.motionZ = item.motionZ;
                n.getEntityData().setInteger(KIND, kind.ordinal());
                n.getEntityData().setInteger(KEY, -100000);
                world.spawnEntity(n);
            }
        }
    }

    public static List<ItemStack> results(ItemStack in, Kind kind, Random r, boolean check) {
        List<ItemStack> out = new ArrayList<>();
        int n = in.getCount();
        if (kind == Kind.SMELTING || kind == Kind.HEATER_BLASTING || kind == Kind.HEATER_SMOKING) {
            if (kind == Kind.HEATER_SMOKING && !(in.getItem() instanceof ItemFood)) return out;
            ItemStack s = FurnaceRecipes.instance().getSmeltingResult(in);
            if (s.isEmpty()) return out;
            ItemStack o = s.copy(); o.setCount(Math.min(s.getCount() * n, 64 * 64)); out.add(o);
            return out;
        }
        if (kind == Kind.HAUNTING) {
            for (Object[] row : nl.melonstudios.create.tileentity.actor.TileEntityEncasedFan.hauntingTable()) {
                ItemStack k = (ItemStack) row[0];
                if (k.getItem() != in.getItem() || k.getMetadata() != OreDictionary.WILDCARD_VALUE && k.getMetadata() != in.getMetadata()) continue;
                for (int i = 1; i + 1 < row.length; i += 2) {
                    ItemStack o = (ItemStack) row[i];
                    float chance = (Float) row[i + 1];
                    if (check) { out.add(o.copy()); break; }
                    if (chance >= 1F) { ItemStack c = o.copy(); c.setCount(o.getCount() * n); out.add(c); }
                    else out.add(roll(o.getItem(), n, chance, r));
                }
                out.removeIf(ItemStack::isEmpty);
                return out;
            }
            return out;
        }
        // washing (Create Legacy+ fan table)
        for (String metal : new String[]{"Iron", "Gold", "Copper", "Zinc", "Tin", "Lead", "Silver", "Nickel", "Aluminum", "Osmium", "Uranium"}) {
            if (!oreIs(in, "crushed" + metal)) continue;
            List<ItemStack> nug = OreDictionary.getOres("nugget" + metal, false);
            if (metal.equals("Iron")) nug = java.util.Collections.singletonList(new ItemStack(Items.IRON_NUGGET));
            if (metal.equals("Gold")) nug = java.util.Collections.singletonList(new ItemStack(Items.GOLD_NUGGET));
            if (nug.isEmpty()) return out;
            ItemStack o = nug.get(0).copy(); o.setCount(9 * n); out.add(o);
            return out;
        }
        Item wool = Item.getItemFromBlock(Blocks.WOOL), gravel = Item.getItemFromBlock(Blocks.GRAVEL), sand = Item.getItemFromBlock(Blocks.SAND), soul = Item.getItemFromBlock(Blocks.SOUL_SAND);
        if (in.getItem() == wool && in.getMetadata() != 0) { out.add(new ItemStack(Blocks.WOOL, n, 0)); return out; }
        if (in.getItem() == gravel) { if (!check) { out.add(roll(Items.FLINT, n, 0.25F, r)); out.add(roll(Items.IRON_NUGGET, n, 0.125F, r)); } else out.add(new ItemStack(Items.FLINT)); out.removeIf(ItemStack::isEmpty); return out; }
        if (in.getItem() == sand && in.getMetadata() == 0) { if (!check) out.add(roll(Items.CLAY_BALL, n, 0.25F, r)); else out.add(new ItemStack(Items.CLAY_BALL)); out.removeIf(ItemStack::isEmpty); return out; }
        if (in.getItem() == sand && in.getMetadata() == 1) { if (!check) out.add(roll(Items.GOLD_NUGGET, n, 0.125F, r)); else out.add(new ItemStack(Items.GOLD_NUGGET)); out.removeIf(ItemStack::isEmpty); return out; }
        if (in.getItem() == soul) { if (!check) { out.add(roll(Items.QUARTZ, n, 0.1F, r)); out.add(roll(Items.GOLD_NUGGET, n, 0.02F, r)); } else out.add(new ItemStack(Items.QUARTZ)); out.removeIf(ItemStack::isEmpty); return out; }
        return out;
    }

    private static ItemStack roll(Item item, int tries, float chance, Random r) {
        int c = 0;
        for (int i = 0; i < tries; i++) if (r.nextFloat() < chance) c++;
        return new ItemStack(item, c);
    }

    private static boolean oreIs(ItemStack s, String ore) {
        for (int id : OreDictionary.getOreIDs(s)) if (ore.equals(OreDictionary.getOreName(id))) return true;
        return false;
    }
}
