package net.bichal.mods.stasis.text;

/**
 * One baked glyph quad's geometry and atlas coordinates, in the units
 * {@link GlyphBaker} is expected to return them in: pixels for x/y, normalized
 * 0..1 for u/v. Immutable, allocation-cheap value carrier.
 */
public record GlyphQuad(float x0, float y0, float x1, float y1,
                         float u0, float v0, float u1, float v1) {
}
