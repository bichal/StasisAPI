package net.bichal.mods.stasis.gpu;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL20;
import org.lwjgl.system.MemoryUtil;

import java.nio.FloatBuffer;
import java.util.List;

import static org.lwjgl.opengl.GL13.GL_TEXTURE0;
import static org.lwjgl.opengl.GL20.GL_COMPILE_STATUS;
import static org.lwjgl.opengl.GL20.GL_FRAGMENT_SHADER;
import static org.lwjgl.opengl.GL20.GL_LINK_STATUS;
import static org.lwjgl.opengl.GL20.GL_VERTEX_SHADER;

/**
 * The one program every {@link QuadMesh} is drawn with. It does what seven of vanilla's do ({@code position_tex},
 * {@code position_tex_color}, {@code gui}, {@code text}, {@code text_intensity}, and those of the items: {@code entity_cutout}
 * and {@code entity_translucent_cull}), down to the alpha they discard at, choosing by quad.
 *
 * <p>Everything drawn goes between {@link #begin} and {@link #end}, which leave OpenGL as vanilla's own GUI drawing
 * does: no program, no vertex array, blending off, texture unit 0 active.
 */
public final class StasisShader {

    static final String[] ATTRIBUTES = {"Position", "UV", "Color", "Source", "Shade"};

    private static final int LIGHT_UNIT = QuadBuffer.BATCH_TEXTURES;

    private static final String VERTEX = """
            #version 150
            in vec3 Position;
            in vec2 UV;
            in vec4 Color;
            in uvec2 Source;
            in float Shade;
            uniform mat4 Transform;
            uniform sampler2D Light;
            out vec2 uv;
            out vec4 color;
            flat out uint texture0;
            flat out uint kind;
            void main() {
                gl_Position = Transform * vec4(Position, 1.0);
                uv = UV;
                color = vec4(Color.rgb * Shade, Color.a);
                if (Source.y >= 4u) {
                    color *= texelFetch(Light, ivec2(15, 15), 0);
                }
                texture0 = Source.x;
                kind = Source.y;
            }
            """;

    private static final String FRAGMENT = """
            #version 150
            uniform sampler2D Textures[8];
            uniform vec4 Tint;
            in vec2 uv;
            in vec4 color;
            flat in uint texture0;
            flat in uint kind;
            out vec4 fragColor;
            // No GUI texture has mipmaps, and derivatives are undefined in a branch: hence the explicit level.
            vec4 texel() {
                switch (int(texture0)) {
                    case 0: return textureLod(Textures[0], uv, 0.0);
                    case 1: return textureLod(Textures[1], uv, 0.0);
                    case 2: return textureLod(Textures[2], uv, 0.0);
                    case 3: return textureLod(Textures[3], uv, 0.0);
                    case 4: return textureLod(Textures[4], uv, 0.0);
                    case 5: return textureLod(Textures[5], uv, 0.0);
                    case 6: return textureLod(Textures[6], uv, 0.0);
                    default: return textureLod(Textures[7], uv, 0.0);
                }
            }
            void main() {
                vec4 result = color;
                if (kind != 2u) {
                    vec4 sampled = texel();
                    if (kind == 6u && sampled.a < 0.1) {
                        discard;
                    }
                    result *= kind == 5u ? sampled.rrrr : sampled;
                }
                // Cutout does not blend, so vanilla never notices a color without alpha. Some mods tint with those.
                if (kind != 6u && (result.a == 0.0 || kind >= 3u && result.a < 0.1)) {
                    discard;
                }
                fragColor = result * Tint;
                if (kind == 0u || kind == 6u) {
                    fragColor.a = 1.0;
                }
            }
            """;

    private static final FloatBuffer MATRIX = MemoryUtil.memAllocFloat(16);
    private static final Matrix4f TRANSFORM = new Matrix4f();

    private static int program;
    private static int transform;
    private static int tint;
    /** The light of text is bound, since {@link #begin}. */
    private static boolean lit;

    private StasisShader() {
    }

    /** Sets up drawing where {@code graphics} is, after what it still holds back. */
    public static void begin(GuiGraphics graphics) {
        graphics.flush();
        if (program == 0) {
            link();
        }
        // Flushing leaves it on in vanilla. Mods that batch in another way may not.
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        // Vanilla's for text and fills. It also leaves the right alpha in a framebuffer that is drawn over the screen.
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager._glUseProgram(program);
        float[] color = RenderSystem.getShaderColor();
        GL20.glUniform4f(tint, color[0], color[1], color[2], color[3]);
    }

    public static void draw(QuadMesh mesh, GuiGraphics graphics) {
        draw(mesh, 0, mesh.batches(), graphics);
    }

    /** Some of the batches of {@code mesh}, for what has something to draw between them. */
    public static void draw(QuadMesh mesh, int from, int to, GuiGraphics graphics) {
        if (mesh.isEmpty() || from == to) {
            return;
        }
        TRANSFORM.set(RenderSystem.getProjectionMatrix()).mul(RenderSystem.getModelViewMatrix())
                .mul(graphics.pose().last().pose()).get(MATRIX);
        GlStateManager._glUniformMatrix4(transform, false, MATRIX);
        if (mesh.lit() && !lit) {
            lit = true;
            LightTexture light = Minecraft.getInstance().gameRenderer.lightTexture();
            GlStateManager._activeTexture(GL_TEXTURE0 + LIGHT_UNIT);
            light.turnOnLightLayer();
            GlStateManager._bindTexture(RenderSystem.getShaderTexture(2));
            light.turnOffLightLayer();
        }
        mesh.draw(from, to);
    }

    public static void end() {
        VertexBuffer.unbind();
        GlStateManager._glUseProgram(0);
        GlStateManager._activeTexture(GL_TEXTURE0);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        lit = false;
    }

    private static void link() {
        int vertex = compile(GL_VERTEX_SHADER, VERTEX);
        int fragment = compile(GL_FRAGMENT_SHADER, FRAGMENT);
        int linked = GlStateManager.glCreateProgram();
        GlStateManager.glAttachShader(linked, vertex);
        GlStateManager.glAttachShader(linked, fragment);
        for (int attribute = 0; attribute < ATTRIBUTES.length; attribute++) {
            GlStateManager._glBindAttribLocation(linked, attribute, ATTRIBUTES[attribute]);
        }
        GlStateManager.glLinkProgram(linked);
        GlStateManager.glDeleteShader(vertex);
        GlStateManager.glDeleteShader(fragment);
        if (GlStateManager.glGetProgrami(linked, GL_LINK_STATUS) == 0) {
            throw new IllegalStateException("Stasis: the shader does not link: " + GlStateManager.glGetProgramInfoLog(linked, 8192));
        }
        transform = GlStateManager._glGetUniformLocation(linked, "Transform");
        tint = GlStateManager._glGetUniformLocation(linked, "Tint");
        GlStateManager._glUseProgram(linked);
        for (int unit = 0; unit < QuadBuffer.BATCH_TEXTURES; unit++) {
            GlStateManager._glUniform1i(GlStateManager._glGetUniformLocation(linked, "Textures[" + unit + "]"), unit);
        }
        GlStateManager._glUniform1i(GlStateManager._glGetUniformLocation(linked, "Light"), LIGHT_UNIT);
        program = linked;
    }

    private static int compile(int type, String source) {
        int shader = GlStateManager.glCreateShader(type);
        GlStateManager.glShaderSource(shader, List.of(source));
        GlStateManager.glCompileShader(shader);
        if (GlStateManager.glGetShaderi(shader, GL_COMPILE_STATUS) == 0) {
            throw new IllegalStateException("Stasis: a shader does not compile: " + GlStateManager.glGetShaderInfoLog(shader, 8192));
        }
        return shader;
    }
}
