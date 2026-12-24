package net.bichal.mods.stasis.invalidate;

import net.bichal.mods.stasis.tree.DirtyFlag;
import net.bichal.mods.stasis.tree.StasisNode;

import java.util.Objects;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Marks a node dirty when a value it shows changes. {@link StasisNode#bindTrigger} polls it once per client tick.
 * The first poll always marks: nothing is read before it, so a trigger can be bound in a constructor.
 */
public abstract class Invalidator {

    /** The one {@code java.util.function} lacks. */
    @FunctionalInterface
    public interface FloatSupplier {
        float getAsFloat();
    }

    private final DirtyFlag flag;
    private boolean polled;

    protected Invalidator(DirtyFlag flag) {
        this.flag = flag;
    }

    /** Reads the value, and says whether it is another than the last time. */
    protected abstract boolean changed();

    public final void poll(StasisNode node) {
        if (changed() | !polled) {
            polled = true;
            node.markDirty(flag);
        }
    }

    /** For whole numbers, without boxing: health, a slot, the width of a bar in pixels. */
    public static Invalidator ofInt(IntSupplier value, DirtyFlag flag) {
        return new Invalidator(flag) {
            private int last;

            @Override
            protected boolean changed() {
                int now = value.getAsInt();
                boolean changed = now != last;
                last = now;
                return changed;
            }
        };
    }

    /** For fractions, without boxing. A change counts once it is more than {@code epsilon} away from the last that did. */
    public static Invalidator ofFloat(FloatSupplier value, float epsilon, DirtyFlag flag) {
        return new Invalidator(flag) {
            private float last = Float.NaN;

            @Override
            protected boolean changed() {
                float now = value.getAsFloat();
                if (Math.abs(now - last) <= epsilon || Float.compare(now, last) == 0) {
                    return false;
                }
                last = now;
                return true;
            }
        };
    }

    /**
     * For anything with an {@code equals}: strings, enums, records, components. The value must be another object once it
     * is different: a list or component that is changed in place equals itself.
     */
    public static Invalidator of(Supplier<?> value, DirtyFlag flag) {
        return new Invalidator(flag) {
            private Object last;

            @Override
            protected boolean changed() {
                Object now = value.get();
                boolean changed = !Objects.equals(now, last);
                last = now;
                return changed;
            }
        };
    }
}
