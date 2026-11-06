package net.bichal.mods.stasis.render;

import net.bichal.mods.stasis.gpu.QuadMesh;
import net.bichal.mods.stasis.tree.StasisNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Walks a Stasis tree once per frame, rebaking only dirty nodes, then issues one
 * batched draw per distinct mesh (one mesh == one texture/atlas, see
 * {@link QuadMesh}). Clean frames cost exactly one draw call per bound mesh and
 * zero CPU-side vertex work; this is the "minimal binding operations and batch
 * draw calls" requirement.
 *
 * <p>A renderer owns one or more root nodes (HUD root, per-screen root, ...) and
 * the set of meshes those roots' widgets write into. Meshes are supplied by
 * callers (RetainUI decides atlas grouping); this class only knows how to walk
 * a tree and when to draw.
 */
public final class StasisRenderer {

    private final List<StasisNode> roots = new ArrayList<>();
    private final Map<String, QuadMesh> meshes;
    private final Function<String, QuadMesh> meshLookup;

    public StasisRenderer(Map<String, QuadMesh> meshes) {
        this.meshes = meshes;
        this.meshLookup = meshes::get;
    }

    public void addRoot(StasisNode root) {
        roots.add(root);
    }

    public void removeRoot(StasisNode root) {
        roots.remove(root);
    }

    /** Call once per logical (client) tick — polls every bound {@code Invalidator}, never per render frame. */
    public void tick() {
        for (StasisNode root : roots) {
            tickSubtree(root);
        }
    }

    private void tickSubtree(StasisNode node) {
        node.pollTriggers();
        if (node instanceof net.bichal.mods.stasis.tree.StasisGroup group) {
            for (StasisNode child : group.children()) {
                tickSubtree(child);
            }
        }
    }

    /**
     * Call once per render frame. Rebakes every dirty node reachable from a
     * root (skipping clean subtrees entirely — see {@link StasisNode}'s
     * propagation contract) then draws every mesh that has live content.
     */
    public void renderFrame() {
        for (StasisNode root : roots) {
            rebakeSubtree(root);
        }
        for (QuadMesh mesh : meshes.values()) {
            mesh.draw();
        }
    }

    private void rebakeSubtree(StasisNode node) {
        if (!node.isDirty()) {
            return; // clean subtree: skip without visiting a single child
        }
        boolean wasGroup = node instanceof net.bichal.mods.stasis.tree.StasisGroup;
        if (wasGroup) {
            // Groups must re-layout (if LAYOUT-dirty) before children rebake,
            // since layout may move children's bounds.
            node.rebake();
            for (StasisNode child : ((net.bichal.mods.stasis.tree.StasisGroup) node).children()) {
                rebakeSubtree(child);
            }
        } else {
            node.rebake();
        }
    }

    /**
     * GL context loss / resize / resource-reload recovery: frees and recreates
     * every mesh, then marks every root subtree fully dirty so the next
     * {@link #renderFrame()} rebakes everything from scratch. RetainUI calls
     * this from NeoForge's resource-reload and display-resize hooks.
     */
    public void reload(Consumer<Map<String, QuadMesh>> meshRecreator) {
        for (QuadMesh mesh : meshes.values()) {
            mesh.close();
        }
        meshRecreator.accept(meshes);
        for (StasisNode root : roots) {
            root.markDirty(net.bichal.mods.stasis.tree.DirtyFlag.LAYOUT);
        }
    }

    public QuadMesh mesh(String key) {
        QuadMesh mesh = meshLookup.apply(key);
        if (mesh == null) {
            throw new IllegalArgumentException("no Stasis mesh registered for key '" + key + "'");
        }
        return mesh;
    }
}
