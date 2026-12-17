/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * component models are 1.20 JSON baked by Power Grid Legacy's model baker as partial models "component/<id>".
 */
package org.patryk3211.powergrid.circuits.components;

import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;
import org.patryk3211.powergrid.client.PGRender;

@SideOnly(Side.CLIENT)
public class ComponentModels {
    public static String key(ResourceLocation componentModelId) {
        // add-on namespaces get their own key (moregrid:fuse must not clash with a powergrid component of the same name)
        return ("powergrid".equals(componentModelId.getNamespace()) ? "" : componentModelId.getNamespace() + "/") + "component/" + componentModelId.getPath();
    }

    /** register every component model as a partial (before model baking) */
    public static void registerAll() {
        for(var component : ComponentRegistry.entries()) {
            for(var id : component.requestedModels()) {
                PGRender.partial(key(id), id.getNamespace() + ":component/" + id.getPath());
            }
        }
    }

    public static IBakedModel getModel(PlacedComponent placed) {
        return PGRender.model(key(placed.component.getModelId(placed)));
    }
}
