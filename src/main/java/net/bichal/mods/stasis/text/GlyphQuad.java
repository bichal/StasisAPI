package net.bichal.mods.stasis.text;

/**
 * One baked glyph's quad geometry and atlas coordinates, in the units
 * {@link GlyphBaker} is expected to return them in (pixels for x/y advance,
 * normalized 0..1 for u/v). Immutable, allocation-cheap value carrier — reused
 * by {@link StasisText} every rebake rather than per-frame.
 */
public record GlyphQuad(float x0, float y0, float x1, float y1,
                         float u0, float v0, float u1, float v1,
                         float advance, int atlasLayer) {
}
