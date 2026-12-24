package net.bichal.mods.stasis.record;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.VertexBuffer;
import net.bichal.mods.stasis.Stasis;
import net.bichal.mods.stasis.gpu.QuadMesh;
import net.bichal.mods.stasis.gpu.StasisShader;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * What some GUI code drew, kept in video memory to be drawn again without running that code. This is the whole
 * library in one class: {@link net.bichal.mods.stasis.tree.StasisWidget widgets} are recordings that know when they
 * are out of date, and a host that keeps track of that itself can use one directly.
 *
 * <pre>{@code
 * if (outOfDate) {                       // rarely
 *     recording.record(this::drawIt);
 * }
 * if (recording.refused()) {
 *     drawIt(graphics);
 * } else {
 *     recording.draw(graphics);          // in every other frame
 * }
 * }</pre>
 */
public final class Recording implements AutoCloseable {

    private static GuiRecorder recorder;
    private static VertexBuffer untouched;
    private static boolean active;

    private final String name;
    private final QuadMesh mesh = new QuadMesh();
    private List<LiveItem> live = List.of();
    /** {@link Stasis#reloads} when it was refused. Another one is another chance: the resources may be to blame. */
    private int refusedAt = -1;

    /** @param name what the log calls it */
    public Recording(String name) {
        this.name = name;
    }

    /**
     * Runs {@code drawing} once, with a {@link GuiGraphics} that takes down what it draws. The pose starts at the
     * identity: {@link #draw} applies the one of the moment.
     *
     * <p>An item that glints or is drawn by code of its own is still drawn in every frame, in its place among the rest.
     * But it may turn out that nothing can be replayed: the code draws entities, scissors, or goes around
     * {@link GuiGraphics}. The recording is {@link #refused} from then on, and does not try again before the next
     * resource reload.
     */
    public void record(Consumer<GuiGraphics> drawing) {
        if (refused()) {
            return;
        }
        List<LiveItem> items = new ArrayList<>(0);
        String refusal = Stasis.shadersReplaced() ? "a resource pack changes the shaders of the GUI" : tryTo(drawing, items);
        if (refusal == null) {
            live = items;
            mesh.replace();
        } else {
            Stasis.LOGGER.info("{} is drawn every frame: {}", name, refusal);
            refusedAt = Stasis.reloads();
            close();
        }
    }

    private static String tryTo(Consumer<GuiGraphics> drawing, List<LiveItem> live) {
        if (active) {
            throw new IllegalStateException("Stasis: a recording was started inside another");
        }
        if (recorder == null) {
            recorder = new GuiRecorder();
            untouched = new VertexBuffer(VertexBuffer.Usage.STATIC);
        }
        float[] color = RenderSystem.getShaderColor();
        float red = color[0], green = color[1], blue = color[2], alpha = color[3];
        active = true;
        try {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            recorder.begin(QuadMesh.scratch(), live);
            BufferUploader.reset();
            // Whatever vanilla draws with, or a buffer of one's own, replaces it.
            BufferUploader.lastImmediateBuffer = untouched;
            drawing.accept(recorder);
            if (BufferUploader.lastImmediateBuffer != untouched) {
                recorder.refuse("it draws without GuiGraphics");
            }
        } finally {
            active = false;
            recorder.end();
            BufferUploader.reset();
            // Looking up what a render type draws with turned it off.
            RenderSystem.enableDepthTest();
            RenderSystem.setShaderColor(red, green, blue, alpha);
        }
        return recorder.refusal();
    }

    /** Whether there is nothing to {@link #draw}, because its code has to run in every frame. */
    public boolean refused() {
        return refusedAt == Stasis.reloads();
    }

    /**
     * For code that draws without {@link GuiGraphics}, before it does: has the recording under way, if there is one,
     * give up and leave the drawing to its host.
     *
     * @return whether there is one, and there is nothing to draw into
     */
    public static boolean refuse(String reason) {
        if (active) {
            recorder.refuse(reason);
        }
        return active;
    }

    /** Draws the last recording at the pose and color of the moment. */
    public void draw(GuiGraphics graphics) {
        if (!isEmpty() && !refuse("it draws another recording")) {
            StasisShader.begin(graphics);
            try {
                drawBetween(graphics);
            } finally {
                StasisShader.end();
            }
        }
    }

    /** For several in a row: {@link #draw} without {@link StasisShader#begin} and {@link StasisShader#end}. */
    public void drawBetween(GuiGraphics graphics) {
        int batch = 0;
        for (int i = 0; i < live.size(); i++) {
            LiveItem item = live.get(i);
            StasisShader.draw(mesh, batch, item.batch(), graphics);
            batch = item.batch();
            StasisShader.end();
            item.draw(graphics);
            StasisShader.begin(graphics);
        }
        StasisShader.draw(mesh, batch, mesh.batches(), graphics);
    }

    public boolean isEmpty() {
        return mesh.isEmpty() && live.isEmpty();
    }

    @Override
    public void close() {
        live = List.of();
        mesh.close();
    }
}
