package org.patryk3211.powergrid.base;

/** Key for a {@link BlockEntityBehaviour} kind (Create's BehaviourType). */
public final class BehaviourType<T extends BlockEntityBehaviour> {
    public final String name;
    public BehaviourType(String name) { this.name = name; }
    public BehaviourType() { this("unnamed"); }
    @Override public String toString() { return "BehaviourType[" + name + "]"; }
}
