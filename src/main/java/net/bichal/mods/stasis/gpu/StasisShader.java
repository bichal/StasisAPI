package net.bichal.mods.stasis.gpu;

import com.mojang.blaze3d.platform.GlStateManager;

import java.nio.FloatBuffer;
import java.util.List;

import static org.lwjgl.opengl.GL20.GL_COMPILE_STATUS;
import static org.lwjgl.opengl.GL20.GL_FRAGMENT_SHADER;
import static org.lwjgl.opengl.GL20.GL_LINK_STATUS;
import static org.lwjgl.opengl.GL20.GL_VERTEX_SHADER;
import static org.lwjgl.opengl.GL20.glAttachShader;
import static org.lwjgl.opengl.GL20.glCompileShader;
import static org.lwjgl.opengl.GL20.glCreateProgram;
import static org.lwjgl.opengl.GL20.glCreateShader;
import static org.lwjgl.opengl.GL20.glDeleteProgram;
import static org.lwjgl.opengl.GL20.glDeleteShader;
import static org.lwjgl.opengl.GL20.glGetProgramInfoLog;
import static org.lwjgl.opengl.GL20.glGetProgrami;
import static org.lwjgl.opengl.GL20.glGetShaderInfoLog;
import static org.lwjgl.opengl.GL20.glGetShaderi;
import static org.lwjgl.opengl.GL20.glLinkProgram;
import static org.lwjgl.opengl.GL20.glShaderSource;

/**
 * The one GLSL program every Stasis mesh draws with: Position/UV/Color in,
 * atlas-sampled-and-tinted color out. Minecraft's own shader pipeline isn't
 * reused here -- {@link VertexFormat} is a custom, compact layout the vanilla
 * {@code CoreShaders} don't know how to read -- so this is a small, dedicated
 * program instead of adapting to vanilla's {@code ShaderInstance} JSON
 * wrapper.
 *
 * <p>Built from raw LWJGL GL20 shader-object calls plus {@code GlStateManager}
 * where it wraps the same operation (confirmed against a real build's
 * GlStateManager dump: {@code _glUseProgram}, {@code _glGetUniformLocation},
 * {@code _glUniformMatrix4}, {@code _glUniform1i}, {@code _glBindAttribLocation}
 * all exist there). One instance is owned by {@link StasisRenderer} and reused
 * across every mesh in a frame -- binding it once per frame, not per mesh, is
 * itself part of the "minimal binding operations" the renderer aims for.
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
        program = glCreateProgram();
        glAttachShader(program, vertex);
        glAttachShader(program, fragment);
        GlStateManager._glBindAttribLocation(program, 0, "Position");
        GlStateManager._glBindAttribLocation(program, 1, "UV");
        GlStateManager._glBindAttribLocation(program, 2, "Color");
        glLinkProgram(program);
        if (glGetProgrami(program, GL_LINK_STATUS) == 0) {
            throw new IllegalStateException("Stasis shader link failed: " + glGetProgramInfoLog(program, 8192));
        }
        glDeleteShader(vertex);
        glDeleteShader(fragment);
        projMatLocation = GlStateManager._glGetUniformLocation(program, "ProjMat");
        use();
        int samplerLocation = GlStateManager._glGetUniformLocation(program, "Sampler0");
        GlStateManager._glUniform1i(samplerLocation, 0); // texture unit 0, see StasisRenderer
    }

    private static int compile(int type, String source) {
        int shader = glCreateShader(type);
        glShaderSource(shader, List.of(source));
        glCompileShader(shader);
        if (glGetShaderi(shader, GL_COMPILE_STATUS) == 0) {
            throw new IllegalStateException("Stasis shader compile failed: " + glGetShaderInfoLog(shader, 8192));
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
        glDeleteProgram(program);
    }
}
