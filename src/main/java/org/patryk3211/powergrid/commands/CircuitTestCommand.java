package org.patryk3211.powergrid.commands;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlockEntity;
import org.patryk3211.powergrid.circuits.components.Components;
import org.patryk3211.powergrid.circuits.schematic.CircuitSchematic;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;
import xyz.amycute.powerchip.IOPinComponent;
import xyz.amycute.powerchip.PowerChips;

import java.util.UUID;

/**
 * /pgcircuit xor <x y z>  - draws the reference relay XOR gate (the play-test circuit) onto the circuit board at x y z,
 *                          exactly as if it had been drawn in the editor: 2 relays + 5 IO pins (A, B, OUT, +V, GND) + traces.
 * /pgcircuit chip <x y z> <x2 y2 z2> - draws a board whose only part is the chip held in the sender's main hand,
 *                          its 5 pads routed to 5 IO pins (to nest a chip inside a chip).
 * Port extra for tests and command blocks (the editor GUI does the same by hand).
 */
public class CircuitTestCommand extends CommandBase {
    @Override public String getName() { return "pgcircuit"; }
    @Override public String getUsage(ICommandSender s) { return "/pgcircuit xor <x y z> | /pgcircuit chip <x y z>"; }
    @Override public int getRequiredPermissionLevel() { return 2; }

    private static PlacedComponent pin(int x, int y, int pin, String label) {
        var p = new PlacedComponent(PowerChips.IO_PIN_COMPONENT, x, y, UUID.randomUUID());
        p.set(IOPinComponent.PIN, pin);
        p.setString(IOPinComponent.PIN_LABEL, label);
        return p;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length < 4) throw new CommandException(getUsage(sender));
        BlockPos pos = parseBlockPos(sender, args, 1, false);
        var te = sender.getEntityWorld().getTileEntity(pos);
        if (!(te instanceof CircuitBoardBlockEntity board)) throw new CommandException("no circuit board at " + pos);
        var s = new CircuitSchematic();
        var front = s.front();
        switch (args[0]) {
            case "xor" -> {
                s.placeComponent(new PlacedComponent(Components.RELAY, 3, 3, UUID.randomUUID()), 3, 3);
                s.placeComponent(new PlacedComponent(Components.RELAY, 9, 9, UUID.randomUUID()), 9, 9);
                s.placeComponent(pin(0, 3, 0, "A"), 0, 3);
                s.placeComponent(pin(8, 9, 1, "B"), 8, 9);
                s.placeComponent(pin(13, 10, 2, "OUT"), 13, 10);
                s.placeComponent(pin(8, 4, 3, "+V"), 8, 4);
                s.placeComponent(pin(0, 14, 4, "GND"), 0, 14);
                front.addHorizontalLine(3, 0, 3);                 // A -> R1 coil
                front.addVerticalLine(3, 5, 14); front.addHorizontalLine(14, 0, 9); front.addVerticalLine(9, 11, 14);   // GND -> both coils
                front.addHorizontalLine(9, 8, 9);                 // B -> R2 coil
                front.addHorizontalLine(4, 6, 8);                 // +V -> R1 common
                front.addVerticalLine(5, 5, 7); front.addHorizontalLine(7, 5, 11); front.addVerticalLine(11, 7, 9);       // R1 NO -> R2 NC
                front.addVerticalLine(5, 1, 3); front.addHorizontalLine(1, 5, 14); front.addVerticalLine(14, 1, 12);
                front.addHorizontalLine(12, 11, 14); front.addVerticalLine(11, 11, 12);                                  // R1 NC -> R2 NO
                front.addHorizontalLine(10, 12, 13);              // R2 common -> OUT
                s.setName("XOR");
            }
            case "chip" -> {
                var held = sender.getCommandSenderEntity() instanceof net.minecraft.entity.player.EntityPlayer p ? p.getHeldItemMainhand() : null;
                if (held == null || held.isEmpty()) throw new CommandException("hold the chip to place");
                var comp = org.patryk3211.powergrid.circuits.components.ComponentRegistry.getComponent(held);
                if (comp == null) throw new CommandException("not a circuit component: " + held);
                var placed = new PlacedComponent(comp, 5, 5, UUID.randomUUID());
                comp.initFromItem(placed, held);
                s.placeComponent(placed, 5, 5);
                s.setName("CHIP2");
                // the chip's pads are laid out by its footprint; route every pad straight to an IO pin on the board edge
                int n = 0;
                var entries = new java.util.ArrayList<>(placed.footprint().getPads().entrySet());
                entries.sort(java.util.Comparator.comparingInt(en -> en.getValue().nodeIndex()));   // IO pins in pin order -> board terminals 8.. = chip pins 1..
                for (var e : entries) {
                    var pad = e.getValue();
                    int px = 5 + e.getKey().x(), py = 5 + e.getKey().y();
                    int idx = pad.nodeIndex();
                    // DIP chips have a row of pads on top and one on the bottom: route each pad straight up / down to an IO pin
                    if (py <= 5 + placed.footprint().getHeight() / 2) {
                        s.placeComponent(pin(px, 0, idx, "P" + (idx + 1)), px, 0);
                        front.addVerticalLine(px, 0, py);
                    } else {
                        s.placeComponent(pin(px, 15, idx, "P" + (idx + 1)), px, 15);
                        front.addVerticalLine(px, py, 15);
                    }
                    n++;
                }
                sender.sendMessage(new TextComponentString("routed " + n + " chip pads"));
            }
            default -> throw new CommandException(getUsage(sender));
        }
        s.rebuildPads();
        board.setSchematic(s);
        sender.sendMessage(new TextComponentString("schematic '" + s.getName() + "' placed: " + s.components().size() + " parts"));
    }
}
