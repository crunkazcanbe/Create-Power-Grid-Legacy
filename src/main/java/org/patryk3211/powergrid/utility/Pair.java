package org.patryk3211.powergrid.utility;

import java.util.Objects;

/** Stand-in for catnip's Pair. */
public class Pair<F, S> {
    private F first; private S second;
    protected Pair(F first, S second) { this.first = first; this.second = second; }
    public static <F, S> Pair<F, S> of(F first, S second) { return new Pair<>(first, second); }
    public F getFirst() { return first; }
    public S getSecond() { return second; }
    public void setFirst(F first) { this.first = first; }
    public void setSecond(S second) { this.second = second; }
    public Pair<S, F> swap() { return of(second, first); }
    @Override public boolean equals(Object o) { return o instanceof Pair && Objects.equals(first, ((Pair<?, ?>) o).first) && Objects.equals(second, ((Pair<?, ?>) o).second); }
    @Override public int hashCode() { return Objects.hash(first, second); }
    @Override public String toString() { return "(" + first + ", " + second + ")"; }
}
