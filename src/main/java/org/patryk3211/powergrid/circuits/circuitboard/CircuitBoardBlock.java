/*
 * Copyright 2025 patryk3211
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Modified 2026 for Minecraft 1.12.2 (Create: Power Grid Legacy).
 */
package org.patryk3211.powergrid.circuits.circuitboard;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.*;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.base.CustomProperties;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.circuits.CircuitItems;
import org.patryk3211.powergrid.circuits.CircuitUtil;
import org.patryk3211.powergrid.circuits.components.IInteractableComponent;
import org.patryk3211.powergrid.circuits.components.IRedstoneComponent;
import org.patryk3211.powergrid.circuits.components.properties.Orientation;
import org.patryk3211.powergrid.circuits.schematic.CircuitSchematic;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;
import org.patryk3211.powergrid.utility.VoxelShape;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** A circuit board: the schematic drawn on the design table as a real circuit (FACING x ROTATION = 12 metadata states). */
public class CircuitBoardBlock extends ElectricBlock {
    public static final PropertyDirection HORIZONTAL_FACING = CustomProperties.HORIZONTAL_FACING;
    public static final PropertyInteger ROTATION = PropertyInteger.create("rotation", 0, 2);
    public static final int GUI_EDIT = 103;

    private static final VoxelShape SHAPE_PLATE = VoxelShape.box(0, 0, 0, 16, 2, 16);

    public CircuitBoardBlock() {
        super(Material.IRON);
        setHardness(0.8f);
        tile(CircuitBoardBlockEntity::new);
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HORIZONTAL_FACING);
        builder.add(ROTATION);
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        var face = ctx.getClickedFace();
        if(face.getAxis() == EnumFacing.Axis.Y) {
            var player = !ctx.isSneaking() ? ctx.getHorizontalDirection() : ctx.getHorizontalDirection().getOpposite();
            return getDefaultState()
                    .withProperty(HORIZONTAL_FACING, player)
                    .withProperty(ROTATION, face == EnumFacing.UP ? 0 : 2);
        } else {
            return getDefaultState()
                    .withProperty(ROTATION, 1)
                    .withProperty(HORIZONTAL_FACING, face.getOpposite());
        }
    }

    @Override
    public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack) {
        super.onBlockPlacedBy(world, pos, state, placer, stack);
        if(world.getTileEntity(pos) instanceof CircuitBoardBlockEntity be) {
            be.setSchematic(CircuitSchematic.fromStack(stack));
            if(stack.hasTagCompound())
                be.setAdditionalData(stack.getTagCompound());
        }
    }

    public static VoxelShape rotate(VoxelShape shapeIn, float x, float y) {
        if(y == 0 && x == 0)
            return shapeIn;
        List<AxisAlignedBB> out = new ArrayList<>();
        for(AxisAlignedBB b : shapeIn.boxes) {
            Vec3d v1 = CircuitUtil.rotateCentered(new Vec3d(b.minX, b.minY, b.minZ), x, EnumFacing.Axis.X);
            v1 = CircuitUtil.rotateCentered(v1, y, EnumFacing.Axis.Y);
            Vec3d v2 = CircuitUtil.rotateCentered(new Vec3d(b.maxX, b.maxY, b.maxZ), x, EnumFacing.Axis.X);
            v2 = CircuitUtil.rotateCentered(v2, y, EnumFacing.Axis.Y);
            out.add(new AxisAlignedBB(v1.x, v1.y, v1.z, v2.x, v2.y, v2.z));
        }
        return new VoxelShape(out);
    }

    public static int getAngleX(IBlockState state) {
        if(!(state.getBlock() instanceof CircuitBoardBlock))
            return 0;
        return state.getValue(ROTATION) * 90;
    }

    public static int getAngleY(IBlockState state) {
        if(!(state.getBlock() instanceof CircuitBoardBlock))
            return 0;
        int angle = switch(state.getValue(HORIZONTAL_FACING)) {
            case NORTH -> 0;
            case EAST -> -90;
            case SOUTH -> 180;
            case WEST -> 90;
            default -> throw new IllegalStateException();
        };
        if(state.getValue(ROTATION) == 2)
            angle -= 180;
        return angle;
    }

    public VoxelShape getShape(IBlockAccess world, BlockPos pos, IBlockState state) {
        var shape = rotate(SHAPE_PLATE, getAngleX(state), getAngleY(state));
        if(world.getTileEntity(pos) instanceof CircuitBoardBlockEntity be)
            shape = be.getShape(state, shape);
        return shape;
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return getShape(source, pos, state).bounds();
    }

    @Override
    public void addCollisionBoxToList(IBlockState state, World world, BlockPos pos, AxisAlignedBB entityBox, List<AxisAlignedBB> out, @Nullable Entity entity, boolean actual) {
        for(AxisAlignedBB b : getShape(world, pos, state).boxes) addCollisionBoxToList(pos, entityBox, out, b);
    }

    @Nullable
    @Override
    public RayTraceResult collisionRayTrace(IBlockState state, World world, BlockPos pos, Vec3d start, Vec3d end) {
        RayTraceResult best = null;
        double bestD = Double.MAX_VALUE;
        for(AxisAlignedBB b : getShape(world, pos, state).boxes) {
            RayTraceResult r = rayTrace(pos, start, end, b);
            if(r != null) {
                double d = r.hitVec.squareDistanceTo(start);
                if(d < bestD) { bestD = d; best = r; }
            }
        }
        return best;
    }

    // ---- the board TE is the IElectric (terminals come from the components)
    @Override
    public int terminalCount() {
        return 0;
    }

    @Override
    public ItemStack getPickBlock(IBlockState state, RayTraceResult target, World world, BlockPos pos, EntityPlayer player) {
        var stack = new ItemStack(this);
        if(world.getTileEntity(pos) instanceof CircuitBoardBlockEntity be) {
            var tag = new NBTTagCompound();
            tag.setTag("Schematic", be.getSchematic().serializeNbt());
            stack.setTagCompound(tag);
        }
        return stack;
    }

    // ---- drops keep the schematic + component temperatures (upstream copy_nbt loot function)
    @Override
    public boolean removedByPlayer(IBlockState state, World world, BlockPos pos, EntityPlayer player, boolean willHarvest) {
        if(willHarvest) return true;
        return super.removedByPlayer(state, world, pos, player, willHarvest);
    }

    @Override
    public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state, @Nullable TileEntity te, ItemStack stack) {
        super.harvestBlock(world, player, pos, state, te, stack);
        world.setBlockToAir(pos);
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        var stack = new ItemStack(this);
        if(world.getTileEntity(pos) instanceof CircuitBoardBlockEntity be) {
            var tag = new NBTTagCompound();
            be.writeDropData(tag);
            stack.setTagCompound(tag);
        }
        drops.add(stack);
    }

    @Override
    public boolean canProvidePower(IBlockState state) {
        // This is to make redstone wire connect
        return true;
    }

    @Override
    public int getWeakPower(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing direction) {
        int output = 0;
        if(world.getTileEntity(pos) instanceof CircuitBoardBlockEntity be) {
            for(var placed : be.getComponents(IRedstoneComponent.class)) {
                var redstone = (IRedstoneComponent) placed.component;
                if(!redstone.isEmitter())
                    continue;
                if(placed.has(Orientation.PROPERTY) && placed.get(Orientation.PROPERTY) != getOrientation(state, direction.getOpposite()))
                    continue;
                output = Math.max(output, redstone.getEmittedLevel(placed));
            }
        }
        return output;
    }

    @Nullable
    public static Orientation getOrientation(IBlockState state, EnumFacing side) {
        var facing = state.getValue(HORIZONTAL_FACING);
        if(state.getValue(ROTATION) == 1) {
            if(side == EnumFacing.UP)
                return Orientation.UP;
            if(side == EnumFacing.DOWN)
                return Orientation.DOWN;
            if(side == facing.rotateYCCW())
                return Orientation.LEFT;
            if(side == facing.rotateY())
                return Orientation.RIGHT;
            return null;
        }
        Orientation orientation;
        if(state.getValue(ROTATION) == 0) {
            orientation = switch (side) {
                case NORTH -> Orientation.UP;
                case EAST -> Orientation.RIGHT;
                case SOUTH -> Orientation.DOWN;
                case WEST -> Orientation.LEFT;
                default -> null;
            };
        } else {
            orientation = switch (side) {
                case NORTH -> Orientation.UP;
                case EAST -> Orientation.LEFT;
                case SOUTH -> Orientation.DOWN;
                case WEST -> Orientation.RIGHT;
                default -> null;
            };
        }
        if(orientation == null)
            return null;
        if(state.getValue(ROTATION) == 0) {
            orientation = switch (facing) {
                case NORTH -> orientation;
                case SOUTH -> orientation.getOpposite();
                case EAST -> orientation.getCounterClockwise();
                case WEST -> orientation.getClockwise();
                default -> throw new IllegalStateException();
            };
        } else {
            orientation = switch (facing) {
                case NORTH -> orientation;
                case SOUTH -> orientation.getOpposite();
                case WEST -> orientation.getCounterClockwise();
                case EAST -> orientation.getClockwise();
                default -> throw new IllegalStateException();
            };
        }
        return orientation;
    }

    public static EnumFacing getDirection(IBlockState state, Orientation orientation) {
        var facing = state.getValue(HORIZONTAL_FACING);
        if(state.getValue(ROTATION) == 1) {
            if(orientation == Orientation.UP)
                return EnumFacing.UP;
            if(orientation == Orientation.DOWN)
                return EnumFacing.DOWN;
            if(orientation == Orientation.LEFT)
                return facing.rotateYCCW();
            if(orientation == Orientation.RIGHT)
                return facing.rotateY();
            throw new IllegalStateException();
        }
        EnumFacing dir;
        if(state.getValue(ROTATION) == 0) {
            dir = switch (orientation) {
                case UP -> EnumFacing.NORTH;
                case RIGHT -> EnumFacing.EAST;
                case DOWN -> EnumFacing.SOUTH;
                case LEFT -> EnumFacing.WEST;
            };
            dir = switch (facing) {
                case NORTH -> dir;
                case SOUTH -> dir.getOpposite();
                case EAST -> dir.rotateY();
                case WEST -> dir.rotateYCCW();
                default -> throw new IllegalStateException();
            };
        } else {
            dir = switch (orientation) {
                case UP -> EnumFacing.SOUTH;
                case RIGHT -> EnumFacing.EAST;
                case DOWN -> EnumFacing.NORTH;
                case LEFT -> EnumFacing.WEST;
            };
            dir = switch (facing) {
                case NORTH -> dir.getOpposite();
                case SOUTH -> dir;
                case EAST -> dir.rotateYCCW();
                case WEST -> dir.rotateY();
                default -> throw new IllegalStateException();
            };
        }
        return dir;
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block sourceBlock, BlockPos sourcePos) {
        super.neighborChanged(state, world, pos, sourceBlock, sourcePos);
        if(!(world.getTileEntity(pos) instanceof CircuitBoardBlockEntity be))
            return;
        var dirVec = sourcePos.subtract(pos);
        var dir = EnumFacing.getFacingFromVector(dirVec.getX(), dirVec.getY(), dirVec.getZ());
        if(Math.abs(dirVec.getX()) + Math.abs(dirVec.getY()) + Math.abs(dirVec.getZ()) != 1)
            return;
        var power = world.getRedstonePower(sourcePos, dir);
        for(var placed : be.getComponents(IRedstoneComponent.class)) {
            var redstone = (IRedstoneComponent) placed.component;
            if(!redstone.isReceiver())
                continue;
            if(placed.has(Orientation.PROPERTY)) {
                if(placed.get(Orientation.PROPERTY) == getOrientation(state, dir)) {
                    redstone.receiveRedstone(placed, power);
                }
            } else {
                redstone.receiveRedstone(placed, power);
            }
        }
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        if(hand != EnumHand.MAIN_HAND || !(world.getTileEntity(pos) instanceof CircuitBoardBlockEntity be))
            return false;
        var hitLocalPos = new Vec3d(hitX, hitY, hitZ);
        hitLocalPos = CircuitUtil.rotateCentered(hitLocalPos, -getAngleY(state), EnumFacing.Axis.Y);
        hitLocalPos = CircuitUtil.rotateCentered(hitLocalPos, -getAngleX(state), EnumFacing.Axis.X);
        for(var placed : be.getComponents(IInteractableComponent.class)) {
            var dynamic = (IInteractableComponent) placed.component;
            var outline = dynamic.getShape(placed).bounds().grow(1 / 32f);
            if(!outline.contains(hitLocalPos))
                continue;
            return dynamic.use(be, placed, player) == EnumActionResult.SUCCESS;
        }
        if(player.isCreative() && player.isSneaking()) {
            if(!world.isRemote)
                be.repairBroken();
            return true;
        } else if(player.isCreative() && player.getHeldItemMainhand().isEmpty() && player.getHeldItemOffhand().isEmpty()) {
            if(!world.isRemote && player instanceof EntityPlayerMP) {
                be.sendData();
                player.openGui(PowerGrid.instance, GUI_EDIT, world, pos.getX(), pos.getY(), pos.getZ());
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean onWrenched(World world, BlockPos pos, IBlockState state, EnumFacing side, float hitX, float hitY, float hitZ) {
        var n = state.withProperty(HORIZONTAL_FACING, state.getValue(HORIZONTAL_FACING).rotateY());
        if(!world.isRemote) {
            world.setBlockState(pos, n, 3);
            if(world.getTileEntity(pos) instanceof CircuitBoardBlockEntity be)
                be.edgeConnect();
        }
        return true;
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rot) {
        return state.withProperty(HORIZONTAL_FACING, rot.rotate(state.getValue(HORIZONTAL_FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
        return state.withRotation(mirrorIn.toRotation(state.getValue(HORIZONTAL_FACING)));
    }

    public static boolean isBoard(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() == net.minecraft.item.Item.getItemFromBlock(CircuitItems.CIRCUIT_BOARD);
    }
}
