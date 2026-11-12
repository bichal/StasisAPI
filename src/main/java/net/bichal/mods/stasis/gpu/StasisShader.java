package net.bichal.mods.stasis.gpu;

import com.mojang.blaze3d.platform.GlStateManager;

import java.nio.FloatBuffer;
import java.util.List;

import static org.lwjgl.opengl.GL20.GL_COMPILE_STATUS;
import static org.lwjgl.opengl.GL20.GL_FRAGMENT_SHADER;
import static org.lwjgl.opengl.GL20.GL_LINK_STATUS;
import static org.lwjgl.opengl.GL20.GL_VERTEX_SHADER;

/**
 * The one GLSL program every Stasis mesh draws with: Position/UV/Color in,
 * atlas-sampled-and-tinted color out. Minecraft's own shader pipeline isn't
 * reused here -- {@link VertexFormat} is a custom, compact layout the vanilla
 * {@code CoreShaders} don't know how to read -- so this is a small, dedicated
 * program instead of adapting to vanilla's {@code ShaderInstance} JSON
 * wrapper.
 *
 * <p>Every call here is {@code GlStateManager}, not raw LWJGL -- confirmed
 * against a real build's GlStateManager dump that this version wraps the
 * entire shader/program surface (including {@code glShaderSource}, which
 * takes a {@code List<String>}, not LWJGL's raw {@code CharSequence}/
 * {@code ByteBuffer} overloads -- a real compile error caught that mismatch).
 * One instance is owned by {@link StasisRenderer} and reused across every
 * mesh in a frame -- binding it once per frame, not per mesh, is itself part
 * of the "minimal binding operations" the renderer aims for.
 */
public final class StasisShader implements AutoCloseable {

    private static final String VERTEX_SRC = """
            #version 150
            in vec2 Position;
            in vec2 UV;
            in vec4 Color;
            uniform mat4 ProjMat;
            out vec2 texCoord;
            out vec4 vertexColor;
            void main() {
                gl_Position = ProjMat * vec4(Position, 0.0, 1.0);
                texCoord = UV;
                vertexColor = Color;
            }
            """;

    private static final String FRAGMENT_SRC = """
            #version 150
            uniform sampler2D Sampler0;
            in vec2 texCoord;
            in vec4 vertexColor;
            out vec4 fragColor;
            void main() {
                vec4 texColor = texture(Sampler0, texCoord);
                fragColor = texColor * vertexColor;
            }
            """;

    private final int program;
    private final int projMatLocation;

    public StasisShader() {
        int vertex = compile(GL_VERTEX_SHADER, VERTEX_SRC);
        int fragment = compile(GL_FRAGMENT_SHADER, FRAGMENT_SRC);
        program = GlStateManager.glCreateProgram();
        GlStateManager.glAttachShader(program, vertex);
        GlStateManager.glAttachShader(program, fragment);
        GlStateManager._glBindAttribLocation(program, 0, "Position");
        GlStateManager._glBindAttribLocation(program, 1, "UV");
        GlStateManager._glBindAttribLocation(program, 2, "Color");
        GlStateManager.glLinkProgram(program);
        if (GlStateManager.glGetProgrami(program, GL_LINK_STATUS) == 0) {
            throw new IllegalStateException("Stasis shader link failed: " + GlStateManager.glGetProgramInfoLog(program, 8192));
        }
        GlStateManager.glDeleteShader(vertex);
        GlStateManager.glDeleteShader(fragment);
        projMatLocation = GlStateManager._glGetUniformLocation(program, "ProjMat");
        use();
        int samplerLocation = GlStateManager._glGetUniformLocation(program, "Sampler0");
        GlStateManager._glUniform1i(samplerLocation, 0); // texture unit 0, see StasisRenderer
    }

    private static int compile(int type, String source) {
        int shader = GlStateManager.glCreateShader(type);
        GlStateManager.glShaderSource(shader, List.of(source));
        GlStateManager.glCompileShader(shader);
        if (GlStateManager.glGetShaderi(shader, GL_COMPILE_STATUS) == 0) {
            throw new IllegalStateException("Stasis shader compile failed: " + GlStateManager.glGetShaderInfoLog(shader, 8192));
        }
        return shader;
    }

    public void use() {
        GlStateManager._glUseProgram(program);
    }

    /**
     * Sets an orthographic projection mapping (0,0) top-left .. (width,height)
     * bottom-right pixel space directly to clip space -- the same convention
     * every widget's {@code x()/y()} already uses.
     */
    public void setOrtho(float width, float height) {
        float l = 0, r = Math.max(width, 1f), b = Math.max(height, 1f), t = 0, n = -1, f = 1;
        float[] m = new float[]{
                2f / (r - l), 0, 0, 0,
                0, 2f / (t - b), 0, 0,
                0, 0, -2f / (f - n), 0,
                -(r + l) / (r - l), -(t + b) / (t - b), -(f + n) / (f - n), 1
        };
        FloatBuffer buffer = FloatBuffer.wrap(m);
        GlStateManager._glUniformMatrix4(projMatLocation, false, buffer);
    }

    @Override
    public void close() {
        GlStateManager.glDeleteProgram(program);
    }
}
