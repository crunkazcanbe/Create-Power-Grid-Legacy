package org.patryk3211.powergrid.commands;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import org.patryk3211.powergrid.base.ScrollValueBehaviour;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;

/**
 * /powergrid info <x y z>          node voltages of a block (debug)
 * /powergrid set <x y z> <slot> <value>   set a value box setting (testing / command blocks)
 * /powergrid stats                 network + wire counts
 * /powergrid wire <x y z> <terminal> <x y z> <terminal> [type]   hang a wire (like using the wire item; for command blocks / tests)
 */
public class PowerGridCommand extends CommandBase {
    @Override public String getName() { return "powergrid"; }
    @Override public String getUsage(ICommandSender sender) { return "/powergrid <info|set|stats> ..."; }
    @Override public int getRequiredPermissionLevel() { return 2; }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length < 1) throw new WrongUsageException(getUsage(sender));
        var world = sender.getEntityWorld();
        switch (args[0]) {
            case "stats" -> {
                var nets = GlobalElectricNetworks.getWorldNetworks(world);
                int nodes = 0;
                for (var n : nets.subnetworks) nodes += n.size();
                sender.sendMessage(new TextComponentString("networks=" + nets.subnetworks.size() + " nodes=" + nodes + " wires=" + nets.wires.size()
                        + " active=" + nets.wires.values().stream().filter(w -> w.wire != null).count() + " devices=" + nets.behaviours.size()));
            }
            case "info" -> {
                BlockPos pos = parseBlockPos(sender, args, 1, false);
                if (world.getTileEntity(pos) instanceof nl.melonstudios.create.tileentity.TileEntityKinetic k)
                    sender.sendMessage(new TextComponentString(String.format("kinetic: %.1f RPM (gen %.1f) impact %.1f cap %.1f | network stress %.1f / %.1f SU%s",
                            k.getSpeed(), k.getGeneratedSpeed(), k.lastStressApplied, k.lastCapacityProvided, k.stress, k.capacity, k.overstressed ? " OVERSTRESSED" : "")
                            + (k instanceof nl.melonstudios.create.tileentity.actor.TileEntityBearingBase br ? String.format(" | bearing angle %.1f", br.angle) : "")));
                var b = BlockEntityBehaviour.get(world, pos, ElectricBehaviour.TYPE);
                if (b == null) { sender.sendMessage(new TextComponentString("no electric block")); return; }
                StringBuilder sb = new StringBuilder("ext:");
                for (var n : b.getExternalNodes()) sb.append(String.format(" %.4fV", n.getVoltage()));
                sb.append(" int:");
                for (var n : b.getInternalNodes()) sb.append(String.format(" %.4f", n.getStateValue()));
                sb.append(" wires:");
                for (var w : b.getInternalWires()) sb.append(String.format(" %.4fA", w.current()));
                sb.append(" | ").append(b.getClass().getSimpleName()).append(" terminals:");
                for (int i = 0; i < 4; i++) if (b.hasTerminal(i)) sb.append(' ').append(i);
                sender.sendMessage(new TextComponentString(sb.toString()));
            }
            case "wiresat" -> {
                BlockPos pos = parseBlockPos(sender, args, 1, false);
                var nets = GlobalElectricNetworks.getWorldNetworks(world);
                StringBuilder sb = new StringBuilder();
                for (int t = 0; t < 4; t++)
                    for (var w : nets.wiresAt(new org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint(pos, t)))
                        sb.append(String.format("#%d t%d %s %s->%s I=%.4fA%s; ", w.id, t, w.type.id, w.endpoint1.getPos(), w.endpoint2.getPos(), w.current(),
                                w.isStringLight() ? String.format(" glow=%.2f filament=%.0fK loads=%s/%s", w.glow, w.filament, w.load1 != null, w.load2 != null) : ""));
                sender.sendMessage(new TextComponentString(sb.length() == 0 ? "no wires" : sb.toString()));
            }
            case "set" -> {
                BlockPos pos = parseBlockPos(sender, args, 1, false);
                int slot = parseInt(args[4]);
                int value = parseInt(args[5]);
                var list = ScrollValueBehaviour.all(world.getTileEntity(pos));
                if (slot < 0 || slot >= list.size()) throw new CommandException("no value slot " + slot);
                list.get(slot).setValue(value);
                sender.sendMessage(new TextComponentString(list.get(slot).label.getUnformattedText() + " = " + list.get(slot).formatValue()));
            }
            case "wire" -> {
                BlockPos a = parseBlockPos(sender, args, 1, false);
                int ta = parseInt(args[4]);
                BlockPos b = parseBlockPos(sender, args, 5, false);
                int tb = parseInt(args[8]);
                var type = org.patryk3211.powergrid.electricity.wire.WireType.get(args.length > 9 ? args[9] : "wire");
                var e1 = new org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint(a, ta);
                var e2 = new org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint(b, tb);
                if (!e1.isValid(world) || !e2.isValid(world)) throw new CommandException("not a terminal");
                var nets = GlobalElectricNetworks.getWorldNetworks(world);
                double len = e1.getExactPosition(world).distanceTo(e2.getExactPosition(world));
                int items = Math.max((int) Math.round(len * type.itemsPerMeter), 1);
                var w = nets.addWire(e1, e2, type, items, -1);
                sender.sendMessage(new TextComponentString("wire " + w.id + " " + type.id + " x" + items + " R=" + w.resistance()));
            }
            default -> throw new WrongUsageException(getUsage(sender));
        }
    }
}
