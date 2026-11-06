package net.bichal.mods.stasis.api;

import net.bichal.mods.stasis.tree.StasisGroup;
import net.bichal.mods.stasis.tree.StasisNode;

/**
 * Implemented by a third-party mod to contribute one widget (a minimap, a
 * status bar, ...) into a host's Stasis tree. {@link #create} is called once,
 * when the host builds or rebuilds its root; the returned node is then owned
 * and ticked/rebaked by the host like any other child — the extension never
 * needs to call into the renderer itself, only call {@code markDirty} on the
 * node it returned (or on nodes it binds via {@code bindTrigger}) when its own
 * state changes. This is the zero-overhead hook: an extension that never goes
 * dirty costs the host nothing past one {@code isDirty()} check per frame.
 *
 * <p>If the returned node is (or contains) a {@code StasisWidget}, the
 * extension must construct it against its own {@code QuadMesh} rather than
 * reaching for the host's internal mesh(es) — a host never hands out a byte
 * range of its own mesh to a third party, so extensions never risk corrupting
 * (or being corrupted by) the host's own geometry. One extra draw call per
 * extension mesh is the deliberate trade for that isolation.
 */
@FunctionalInterface
public interface StasisExtensionPoint {
    StasisNode create(StasisGroup host);
}
