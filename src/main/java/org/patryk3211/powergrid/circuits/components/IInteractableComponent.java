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
package org.patryk3211.powergrid.circuits.components;

import net.minecraft.util.EnumActionResult;
import net.minecraft.entity.player.EntityPlayer;
import org.patryk3211.powergrid.utility.VoxelShape;
import javax.annotation.Nonnull;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlockEntity;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;

public interface IInteractableComponent {
    VoxelShape getShape(@Nonnull PlacedComponent placed);

    EnumActionResult use(CircuitBoardBlockEntity be, PlacedComponent component, EntityPlayer player);

    static VoxelShape extrudedFootprint(@Nonnull PlacedComponent placed, float height) {
        var footprint = placed.footprint();
        return VoxelShape.unit(
                placed.x / 16f, Component.BASE_Y, placed.y / 16f,
                (placed.x + footprint.getWidth()) / 16f, Component.BASE_Y + height, (placed.y + footprint.getHeight()) / 16f
        );
    }
}
