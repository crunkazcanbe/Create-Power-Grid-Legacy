#!/usr/bin/env python3
"""Copy upstream Power Grid / Power Chip sources and apply mechanical 1.20 -> 1.12 / Java 8 edits.
usage: port.py <upstream-root> <rel-path-or-dir> [...]  (paths relative to src/main/java/org/patryk3211/powergrid)"""
import os, re, sys
UP = os.path.expanduser('~/mc-mods/_create-reference/pg/PowerGrid/src/main/java/org/patryk3211/powergrid')
DST = os.path.expanduser('~/mc-mods/powergrid-1122/src/main/java/org/patryk3211/powergrid')
SUBS = [
    (r'import org\.jetbrains\.annotations\.Nullable;', 'import javax.annotation.Nullable;'),
    (r'import org\.jetbrains\.annotations\.NotNull;', 'import javax.annotation.Nonnull;'),
    (r'@NotNull\b', '@Nonnull'),
    (r'import net\.minecraft\.util\.Mth;', 'import org.patryk3211.powergrid.utility.Mth;'),
    (r'import net\.createmod\.catnip\.data\.Pair;', 'import org.patryk3211.powergrid.utility.Pair;'),
    (r'import org\.slf4j\.Logger;', 'import org.apache.logging.log4j.Logger;'),
]
HEADER_NOTE = ' *\n * Modified 2026 for Minecraft 1.12.2 (Create: Power Grid Legacy).\n'
VEC = [
    (r'import net\.minecraft\.world\.phys\.Vec3;', 'import net.minecraft.util.math.Vec3d;'),
    (r'\bVec3\b', 'Vec3d'), (r'\.lengthSqr\(\)', '.lengthSquared()'), (r'\.length\(\)', '.lengthVector()'),
    (r'\.cross\(', '.crossProduct('), (r'\.dot\(', '.dotProduct('),
]
MISC = [

    (r'\.relative\(', '.offset('), (r'\.setValue\(', '.withProperty('), (r'\bdefaultBlockState\(\)', 'getDefaultState()'),
    (r'\.getClockWise\(\)', '.rotateY()'), (r'\.getCounterClockWise\(\)', '.rotateYCCW()'), (r'\.getStepX\(\)', '.getXOffset()'),
    (r'\.getStepY\(\)', '.getYOffset()'), (r'\.getStepZ\(\)', '.getZOffset()'), (r'\bsetChanged\(\)', 'markDirty()'),
    (r'\.getBlockEntity\(', '.getTileEntity('), (r'\blevel\.blockEntityChanged\(([^)]*)\)', r'level.markChunkDirty(\1, null)'),
    (r'(?<![\w.])level\b(?!\()', 'world'), (r'\.isShiftKeyDown\(\)', '.isSneaking()'), (r'\.getMainHandItem\(\)', '.getHeldItemMainhand()'),
    (r'\.getItemInHand\(', '.getHeldItem('), (r'\.getRandom\(\)', '.rand'), (r'\.addParticle\(', '.spawnParticle('),
    (r'\.getGameTime\(\)', '.getTotalWorldTime()'), (r'\.sendSystemMessage\(', '.sendMessage('), (r'\.displayClientMessage\(', '.sendStatusMessage('),
    (r'import net\.minecraft\.core\.particles\.ParticleTypes;', 'import net.minecraft.util.EnumParticleTypes;'),
    (r'ParticleTypes\.SMOKE\b', 'EnumParticleTypes.SMOKE_NORMAL'), (r'ParticleTypes\.FLAME\b', 'EnumParticleTypes.FLAME'),
    (r'ParticleTypes\.ELECTRIC_SPARK\b', 'EnumParticleTypes.FIREWORKS_SPARK'), (r'ParticleTypes\.LARGE_SMOKE\b', 'EnumParticleTypes.SMOKE_LARGE'),
    (r'import com\.simibubi\.create\.foundation\.blockEntity\.behaviour\.scrollValue\.ScrollValueBehaviour;', 'import org.patryk3211.powergrid.base.ScrollValueBehaviour;'),
    (r'import com\.simibubi\.create\.api\.equipment\.goggles\.IHaveGoggleInformation;', 'import org.patryk3211.powergrid.base.IHaveGoggleInformation;'),
    (r'import com\.simibubi\.create\.content\.equipment\.goggles\.IHaveGoggleInformation;', 'import org.patryk3211.powergrid.base.IHaveGoggleInformation;'),

    (r'(?<![\w.])List\.of\(', 'com.google.common.collect.ImmutableList.of('), (r'(?<![\w.])Set\.of\(', 'com.google.common.collect.ImmutableSet.of('),
    (r'(?<![\w.])Map\.of\(', 'com.google.common.collect.ImmutableMap.of('), (r'(?<![\w.])List\.copyOf\(', 'com.google.common.collect.ImmutableList.copyOf('),
    (r'(?<![\w.])Set\.copyOf\(', 'com.google.common.collect.ImmutableSet.copyOf('),
    (r'\.toList\(\)', '.collect(java.util.stream.Collectors.toList())'),
    (r'\bIllegalCallerException\b', 'IllegalStateException'),
    (r'(\n\s*)((?:private |public |protected )?(?:static )?record \w+\()', r'\1@com.github.bsideup.jabel.Desugar\1\2'),

    (r'import net\.minecraft\.ChatFormatting;', 'import net.minecraft.util.text.TextFormatting;'), (r'\bChatFormatting\b', 'TextFormatting'),
    (r'import net\.minecraft\.network\.chat\.Component;', 'import net.minecraft.util.text.ITextComponent;'),
    (r'import net\.minecraft\.network\.chat\.MutableComponent;\n', ''), (r'\bMutableComponent\b', 'ITextComponent'),
    (r'import net\.minecraft\.world\.phys\.AABB;', 'import net.minecraft.util.math.AxisAlignedBB;'), (r'\bAABB\b', 'AxisAlignedBB'),
    (r'import net\.minecraft\.world\.level\.block\.Rotation;', 'import net.minecraft.util.Rotation;'),
    (r'import net\.minecraft\.world\.level\.block\.Mirror;', 'import net.minecraft.util.Mirror;'),
    (r'import net\.minecraft\.world\.phys\.shapes\.VoxelShape;', 'import org.patryk3211.powergrid.utility.VoxelShape;'),
    (r'import net\.minecraft\.world\.phys\.shapes\.Shapes;\n', ''), (r'\bShapes\.box\(', 'VoxelShape.unit('), (r'\bShapes\.or\(', 'VoxelShape.or('),
    (r'\bShapes\.block\(\)', 'VoxelShape.FULL'), (r'\bShapes\.empty\(\)', 'VoxelShape.EMPTY'),
    (r'import (com\.simibubi\.create\.foundation\.utility|net\.createmod\.catnip\.math)\.VoxelShaper;', 'import org.patryk3211.powergrid.utility.VoxelShaper;'),
    (r'import net\.minecraft\.world\.InteractionResult;', 'import net.minecraft.util.EnumActionResult;'), (r'\bInteractionResult\b', 'EnumActionResult'),
    (r'import net\.minecraft\.world\.InteractionHand;', 'import net.minecraft.util.EnumHand;'), (r'\bInteractionHand\b', 'EnumHand'),
    (r'import net\.minecraft\.world\.level\.BlockGetter;', 'import net.minecraft.world.IBlockAccess;'), (r'\bBlockGetter\b', 'IBlockAccess'),
    (r'import net\.minecraft\.world\.item\.Item;', 'import net.minecraft.item.Item;'),
    (r'import net\.minecraft\.server\.level\.ServerLevel;', 'import net.minecraft.world.WorldServer;'), (r'\bServerLevel\b', 'WorldServer'),
    (r'import net\.minecraft\.server\.level\.ServerPlayer;', 'import net.minecraft.entity.player.EntityPlayerMP;'), (r'\bServerPlayer\b', 'EntityPlayerMP'),
    (r'import net\.minecraft\.world\.entity\.Entity;', 'import net.minecraft.entity.Entity;'),
    (r'import net\.minecraft\.world\.entity\.LivingEntity;', 'import net.minecraft.entity.EntityLivingBase;'), (r'\bLivingEntity\b', 'EntityLivingBase'),
    (r'import net\.minecraft\.sounds\.SoundSource;', 'import net.minecraft.util.SoundCategory;'), (r'\bSoundSource\b', 'SoundCategory'),
    (r'import net\.minecraft\.world\.level\.LevelAccessor;', 'import net.minecraft.world.World;'), (r'\bLevelAccessor\b', 'World'),
    (r'import net\.minecraft\.util\.Mth;', 'import org.patryk3211.powergrid.utility.Mth;'),
    (r'import net\.minecraft\.nbt\.Tag;', 'import net.minecraftforge.common.util.Constants;'), (r'\bTag\.TAG_COMPOUND\b', 'Constants.NBT.TAG_COMPOUND'),
    (r'\bTag\.TAG_FLOAT\b', 'Constants.NBT.TAG_FLOAT'), (r'\bTag\.TAG_DOUBLE\b', 'Constants.NBT.TAG_DOUBLE'), (r'\bTag\.TAG_INT\b', 'Constants.NBT.TAG_INT'),
    (r'\bTag\.TAG_STRING\b', 'Constants.NBT.TAG_STRING'), (r'\bTag\.TAG_LIST\b', 'Constants.NBT.TAG_LIST'),
    (r'import net\.createmod\.catnip\.data\.Pair;', 'import org.patryk3211.powergrid.utility.Pair;'),
    (r'import com\.simibubi\.create\.foundation\.blockEntity\.SmartBlockEntity;', 'import org.patryk3211.powergrid.base.SmartBlockEntity;'),
    (r'import com\.simibubi\.create\.foundation\.blockEntity\.behaviour\.BlockEntityBehaviour;', 'import org.patryk3211.powergrid.base.BlockEntityBehaviour;'),
    (r'import com\.simibubi\.create\.foundation\.blockEntity\.behaviour\.BehaviourType;', 'import org.patryk3211.powergrid.base.BehaviourType;'),
    (r'import net\.createmod\.catnip\.lang\.Lang;', 'import org.patryk3211.powergrid.utility.Lang;'),
    # nbt api
    (r'\.putFloat\(', '.setFloat('), (r'\.putInt\(', '.setInteger('), (r'\.putDouble\(', '.setDouble('), (r'\.putBoolean\(', '.setBoolean('),
    (r'\.putByte\(', '.setByte('), (r'\.putString\(', '.setString('), (r'\.putLong\(', '.setLong('), (r'\.putShort\(', '.setShort('),
    (r'\.putIntArray\(', '.setIntArray('), (r'\.putUUID\(', '.setUniqueId('), (r'\.getUUID\(', '.getUniqueId('),
    (r'\.getInt\(', '.getInteger('), (r'\.getCompound\(', '.getCompoundTag('), (r'\.getList\(', '.getTagList('), (r'\.contains\("', '.hasKey("'),
    (r'\.getBlockState\(\)\.getBlock\(\)', '.getBlockType()'),
    (r'\bworldPosition\b', 'pos'),
    (r'import net\.minecraft\.util\.RandomSource;', 'import java.util.Random;'), (r'\bRandomSource\b', 'Random'),
    (r'import net\.minecraft\.network\.FriendlyByteBuf;', 'import net.minecraft.network.PacketBuffer;'), (r'\bFriendlyByteBuf\b', 'PacketBuffer'),
    (r'import net\.minecraft\.nbt\.CompoundTag;', 'import net.minecraft.nbt.NBTTagCompound;'), (r'\bCompoundTag\b', 'NBTTagCompound'),
    (r'import net\.minecraft\.nbt\.ListTag;', 'import net.minecraft.nbt.NBTTagList;'), (r'\bListTag\b', 'NBTTagList'),
    (r'import net\.minecraft\.core\.BlockPos;', 'import net.minecraft.util.math.BlockPos;'),
    (r'import net\.minecraft\.core\.Direction;', 'import net.minecraft.util.EnumFacing;'), (r'\bDirection\b', 'EnumFacing'),
    (r'import net\.minecraft\.world\.level\.Level;', 'import net.minecraft.world.World;'), (r'\bLevel\b(?!\w)', 'World'),
    (r'import net\.minecraft\.world\.level\.block\.state\.BlockState;', 'import net.minecraft.block.state.IBlockState;'), (r'\bBlockState\b', 'IBlockState'),
    (r'import net\.minecraft\.world\.item\.ItemStack;', 'import net.minecraft.item.ItemStack;'),
    (r'import net\.minecraft\.world\.entity\.player\.Player;', 'import net.minecraft.entity.player.EntityPlayer;'), (r'\bPlayer\b(?![\w(])', 'EntityPlayer'),
    (r'import net\.minecraft\.resources\.ResourceLocation;', 'import net.minecraft.util.ResourceLocation;'),
    (r'import net\.minecraft\.world\.level\.block\.Block;', 'import net.minecraft.block.Block;'),
    (r'import net\.minecraft\.world\.level\.block\.entity\.BlockEntity;', 'import net.minecraft.tileentity.TileEntity;'), (r'\bBlockEntity\b', 'TileEntity'),
    (r'import net\.fabricmc\.api\.EnvType;\n', ''), (r'import net\.fabricmc\.api\.Environment;\n', ''),
    (r'@Environment\(EnvType\.CLIENT\)', '@SideOnly(Side.CLIENT)'),
    (r'\.isClientSide\b', '.isRemote'),
]
NBT = [
    (r'import net\.minecraft\.nbt\.Tag;', 'import net.minecraft.nbt.NBTBase;'), (r'(?<![\w.])Tag\b(?!\.TAG)', 'NBTBase'),
    (r'import net\.minecraft\.nbt\.(Int|Float|Byte|String|LongArray|Double|Long|Short|IntArray)Tag;', r'import net.minecraft.nbt.NBTTag\1;'),
    (r'\b(Int|Float|Byte|String|LongArray|Double|Long|Short|IntArray)Tag\.valueOf\(', r'new NBTTag\1('),
    (r'\b(Int|Float|Byte|String|LongArray|Double|Long|Short|IntArray)Tag\b', r'NBTTag\1'),
    (r'\.getAsInt\(\)', '.getInt()'), (r'\.getAsFloat\(\)', '.getFloat()'), (r'\.getAsByte\(\)', '.getByte()'), (r'\.getAsString\(\)', '.getString()'),
    (r'\.getAsDouble\(\)', '.getDouble()'), (r'\.getAsLong\(\)', '.getLong()'),
    (r'\.hasTag\(\)', '.hasTagCompound()'), (r'\.getTag\(\)', '.getTagCompound()'), (r'\.setTag\(', '.setTagCompound('),
    (r'\.isShiftKeyDown\(\)', '.isSneaking()'), (r'\.getBlockEntity\(', '.getTileEntity('),
    (r'\bComponent\.literal\(', 'new net.minecraft.util.text.TextComponentString('), (r'\bComponent\.translatable\(', 'new net.minecraft.util.text.TextComponentTranslation('),
]
def conv(src):
    chat = 'import net.minecraft.network.chat.Component;' in src
    for a, b in SUBS: src = re.sub(a, b, src)
    for a, b in NBT: src = re.sub(a, b, src)
    if chat: src = re.sub(r'(?<![\w.])Component\b(?!\.)', 'ITextComponent', src)
    if 'Vec3;' in src: 
        for a, b in VEC: src = re.sub(a, b, src)
    for a, b in MISC: src = re.sub(a, b, src)
    if '@SideOnly' in src and 'import net.minecraftforge.fml.relauncher.SideOnly' not in src:
        src = re.sub(r'(\npackage [^;]+;\n)', r'\1\nimport net.minecraftforge.fml.relauncher.Side;\nimport net.minecraftforge.fml.relauncher.SideOnly;', src, count=1)
    # note modification inside the Apache header
    src = re.sub(r'( \* limitations under the License\.\n)', r'\1' + HEADER_NOTE, src, count=1)
    return src
def copy(rel):
    s = os.path.join(UP, rel)
    if os.path.isdir(s):
        for root, _, files in os.walk(s):
            for f in files:
                if f.endswith('.java'): copy(os.path.relpath(os.path.join(root, f), UP))
        return
    d = os.path.join(DST, rel)
    if os.path.exists(d) and '-f' not in sys.argv: print('skip existing', rel); return
    os.makedirs(os.path.dirname(d), exist_ok=True)
    open(d, 'w').write(conv(open(s).read()))
    print('ported', rel)
for a in sys.argv[1:]:
    if a != '-f': copy(a)
