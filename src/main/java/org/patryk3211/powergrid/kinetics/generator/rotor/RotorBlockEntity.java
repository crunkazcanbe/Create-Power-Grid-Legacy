/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.generator.rotor;

import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.SmartBlockEntity;
import org.patryk3211.powergrid.kinetics.generator.IRotorAssemblyPart;

import java.util.List;

public abstract class RotorBlockEntity extends SmartBlockEntity {
    protected RotorBehaviour rotorBehaviour;

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        rotorBehaviour = new RotorBehaviour(this, ((IRotorAssemblyPart) getBlockType()).getInertia(), damageRadius());
        behaviours.add(rotorBehaviour);
    }

    public RotorBehaviour getRotor() {
        behaviours();
        return rotorBehaviour;
    }

    protected abstract float damageRadius();
}
