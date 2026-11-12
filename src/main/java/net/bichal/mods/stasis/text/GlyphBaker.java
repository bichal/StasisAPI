package net.bichal.mods.stasis.text;

import java.util.List;

/**
 * Strategy for turning a whole string into baked {@link GlyphQuad}s.
 * Deliberately not implemented inside Stasis API itself: real glyph shaping
 * (bidi, font fallback, kerning) means going through Minecraft's own
 * {@code Font.drawInBatch} and capturing what it would have drawn, which is
 * host-specific, version-fragile, and not something Stasis API should pin
 * itself to. The host (RetainUI, or any other consumer) supplies the real
 * implementation; Stasis API only defines the contract and the dirty-flag
 * wiring around it ({@link StasisText}).
 *
 * <p>A whole-string contract rather than per-character: Minecraft's own glyph
 * shaping already handles bidi/fallback/kerning correctly for the whole
 * string in one pass, and re-deriving that character-by-character would both
 * duplicate and risk disagreeing with it.
 */
@FunctionalInterface
public interface GlyphBaker {
    /**
     * @param text the string to bake, already fully resolved (no formatting codes).
     * @param x    left edge, in pixels.
     * @param y    baseline/top, in pixels (host-defined convention; RetainUI
     *             uses top-left, matching vanilla {@code Font.drawInBatch}).
     * @param rgba packed 0xAABBGGRR text color.
     * @return every glyph quad the string baked to, in no particular order.
     */
    List<GlyphQuad> bakeString(String text, float x, float y, int rgba);
}
