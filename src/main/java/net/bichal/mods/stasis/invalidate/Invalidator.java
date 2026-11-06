package net.bichal.mods.stasis.invalidate;

import net.bichal.mods.stasis.tree.DirtyFlag;
import net.bichal.mods.stasis.tree.StasisNode;

import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * A cheap, allocation-free "did this change since I last looked" check bound to
 * a node via {@link StasisNode#bindTrigger}. Two flavours are provided as static
 * factories to avoid boxing on the hot (per-tick) path for the common numeric
 * case; {@link #of(Supplier, DirtyFlag)} covers everything else at the cost of
 * boxing whatever {@code T} is.
 *
 * @param <T> the polled value's type, for the generic/boxing variant only.
 */
public abstract class Invalidator<T> {

    public abstract void poll(StasisNode node);

    /** Triggers on int-valued state (health, armor points, xp level, hotbar slot...). */
    public static Invalidator<Integer> ofInt(IntSupplier supplier, DirtyFlag flag) {
        return new Invalidator<>() {
            int previous = supplier.getAsInt();

            @Override
            public void poll(StasisNode node) {
                int current = supplier.getAsInt();
                if (current != previous) {
                    previous = current;
                    node.markDirty(flag);
                }
            }
        };
    }

    /** Triggers on float-valued state (health as a fraction, saturation, scaled widths...). */
    public static Invalidator<Float> ofFloat(Supplier<Float> supplier, float epsilon, DirtyFlag flag) {
        return new Invalidator<>() {
            float previous = supplier.get();

            @Override
            public void poll(StasisNode node) {
                float current = supplier.get();
                if (Math.abs(current - previous) > epsilon) {
                    previous = current;
                    node.markDirty(flag);
                }
            }
        };
    }

    /** General-purpose trigger for any equals()-comparable state (strings, enums, records). */
    public static <T> Invalidator<T> of(Supplier<T> supplier, DirtyFlag flag) {
        return new Invalidator<>() {
            T previous = supplier.get();

            @Override
            public void poll(StasisNode node) {
                T current = supplier.get();
                if (!java.util.Objects.equals(current, previous)) {
                    previous = current;
                    node.markDirty(flag);
                }
            }
        };
    }
}
