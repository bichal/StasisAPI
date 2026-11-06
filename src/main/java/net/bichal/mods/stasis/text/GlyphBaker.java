package net.bichal.mods.stasis.text;

/**
 * Strategy for turning one character (plus its running pen position) into a
 * {@link GlyphQuad}. Deliberately not implemented inside Stasis API itself:
 * looking up a real glyph's atlas UV means reaching into Minecraft's font
 * internals ({@code net.minecraft.client.gui.font.FontSet}/{@code BakedGlyph}),
 * which differ enough release to release that pinning Stasis API to one exact
 * shape would break on every Minecraft bump. The host (RetainUI, or any other
 * consumer) supplies the real implementation; Stasis API only defines the
 * contract and the zero-allocation baking loop that calls it
 * ({@link StasisText}).
 */
@FunctionalInterface
public interface GlyphBaker {
    /**
     * @param codePoint the character to bake.
     * @param penX      current pen x, in pixels, before this glyph.
     * @param penY      current pen y (baseline), in pixels.
     * @param italic    whether to apply the vanilla italic shear.
     * @param bold      whether to apply the vanilla bold double-strike.
     * @param rgba      packed 0xAABBGGRR text color for this run.
     * @return this glyph's quad, or {@code null} for a non-renderable code point (e.g. a space).
     */
    GlyphQuad bake(int codePoint, float penX, float penY, boolean italic, boolean bold, int rgba);

    /** Horizontal advance for a code point without baking a quad (spaces, layout probing). */
    float advanceOf(int codePoint, boolean bold);
}
