package com.grafkom.raster;

import org.lwjgl.BufferUtils;
import org.lwjgl.glfw.GLFWErrorCallback;
import org.lwjgl.opengl.GL;

import java.nio.FloatBuffer;

import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL33.*;

/**
 * Aplikasi utama RasterDisplaySuite (Minggu 14). Software rasterizer di sisi CPU (PixmapBuffer +
 * RasterAlgorithms + SceneRenderer) ditampilkan sebagai tekstur layar penuh (fullscreen quad)
 * pada OpenGL 3.3 Core Profile dengan filter GL_NEAREST agar kisi piksel terlihat tegas.
 */
public class RasterDisplayApp {
    private static final int WIN_W = 800, WIN_H = 600;

    private long window;
    private int shaderProgram, vao, textureId;
    private final PixmapBuffer mainCanvas = new PixmapBuffer(SceneRenderer.RASTER_W, SceneRenderer.RASTER_H);
    private final SceneRenderer scene = new SceneRenderer();

    private static final String VERT_SRC =
            "#version 330 core\n" +
            "layout (location = 0) in vec2 aPos;\n" +
            "layout (location = 1) in vec2 aUV;\n" +
            "out vec2 TexCoord;\n" +
            "void main() {\n" +
            "    TexCoord = aUV;\n" +
            "    gl_Position = vec4(aPos, 0.0, 1.0);\n" +
            "}";

    private static final String FRAG_SRC =
            "#version 330 core\n" +
            "in vec2 TexCoord;\n" +
            "out vec4 FragColor;\n" +
            "uniform sampler2D rasterTex;\n" +
            "void main() {\n" +
            "    FragColor = vec4(texture(rasterTex, TexCoord).rgb, 1.0);\n" +
            "}";

    public void run() {
        initGL();
        updateWindowTitle();
        loop();
        glfwDestroyWindow(window);
        glfwTerminate();
    }

    private int compile(int type, String src) {
        int sh = glCreateShader(type);
        glShaderSource(sh, src);
        glCompileShader(sh);
        if (glGetShaderi(sh, GL_COMPILE_STATUS) == GL_FALSE) {
            throw new IllegalStateException("Shader gagal dikompilasi: " + glGetShaderInfoLog(sh));
        }
        return sh;
    }

    private void initGL() {
        GLFWErrorCallback.createPrint(System.err).set();
        if (!glfwInit()) throw new IllegalStateException("Gagal inisialisasi GLFW");
        glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 3);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 3);
        glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_CORE_PROFILE);
        glfwWindowHint(GLFW_OPENGL_FORWARD_COMPAT, GLFW_TRUE);
        window = glfwCreateWindow(WIN_W, WIN_H, "Minggu 14 - Display Raster Suite", 0, 0);
        if (window == 0) throw new IllegalStateException("Gagal membuat jendela GLFW (butuh OpenGL 3.3)");
        glfwMakeContextCurrent(window);
        glfwSwapInterval(1);
        GL.createCapabilities();

        // Viewport mengikuti ukuran framebuffer (aman untuk layar dengan skala DPI > 100%)
        int[] fw = new int[1], fh = new int[1];
        glfwGetFramebufferSize(window, fw, fh);
        glViewport(0, 0, fw[0], fh[0]);
        glfwSetFramebufferSizeCallback(window, (w, width, height) -> glViewport(0, 0, width, height));

        // Setup Shader & Fullscreen Quad
        int vs = compile(GL_VERTEX_SHADER, VERT_SRC);
        int fs = compile(GL_FRAGMENT_SHADER, FRAG_SRC);
        shaderProgram = glCreateProgram();
        glAttachShader(shaderProgram, vs);
        glAttachShader(shaderProgram, fs);
        glLinkProgram(shaderProgram);
        if (glGetProgrami(shaderProgram, GL_LINK_STATUS) == GL_FALSE) {
            throw new IllegalStateException("Program shader gagal di-link: " + glGetProgramInfoLog(shaderProgram));
        }
        glDeleteShader(vs);
        glDeleteShader(fs);

        float[] quad = {
                -1f,  1f, 0f, 0f,
                -1f, -1f, 0f, 1f,
                 1f, -1f, 1f, 1f,
                -1f,  1f, 0f, 0f,
                 1f, -1f, 1f, 1f,
                 1f,  1f, 1f, 0f
        };
        vao = glGenVertexArrays();
        int vbo = glGenBuffers();
        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        FloatBuffer fb = BufferUtils.createFloatBuffer(quad.length).put(quad).flip();
        glBufferData(GL_ARRAY_BUFFER, fb, GL_STATIC_DRAW);
        glVertexAttribPointer(0, 2, GL_FLOAT, false, 4 * Float.BYTES, 0);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 2, GL_FLOAT, false, 4 * Float.BYTES, 2L * Float.BYTES);
        glEnableVertexAttribArray(1);

        // Tekstur Display Raster (GL_NEAREST agar kotak piksel terlihat tegas)
        textureId = glGenTextures();
        glBindTexture(GL_TEXTURE_2D, textureId);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        setupCallbacks();
    }

    private void setupCallbacks() {
        glfwSetKeyCallback(window, (win, key, scancode, action, mods) -> {
            if (action == GLFW_PRESS || action == GLFW_REPEAT) {
                if (key == GLFW_KEY_LEFT) scene.spriteX -= 3;
                if (key == GLFW_KEY_RIGHT) scene.spriteX += 3;
                if (key == GLFW_KEY_UP) scene.spriteY -= 3;
                if (key == GLFW_KEY_DOWN) scene.spriteY += 3;
            }
            if (action == GLFW_PRESS) {
                if (key == GLFW_KEY_1) scene.activeScene = 1; // Bresenham vs Anti-Aliasing
                if (key == GLFW_KEY_2) scene.activeScene = 2; // Region Filling (Flood & Boundary Fill)
                if (key == GLFW_KEY_3) scene.activeScene = 3; // Scan-Line Polygon Filling
                if (key == GLFW_KEY_4) scene.activeScene = 4; // Pixmap Manipulation & Combination
                if (key == GLFW_KEY_5) scene.activeScene = 5; // Integrasi Seluruh Algoritma Raster
                if (key == GLFW_KEY_6) scene.activeScene = 6; // Perbandingan Anti-Aliasing + zoom piksel
                if (key == GLFW_KEY_A) scene.aaMode = (scene.aaMode + 1) % 3;
                if (key == GLFW_KEY_M) scene.manipMode = (scene.manipMode + 1) % SceneRenderer.MANIP_NAMES.length;
                if (key == GLFW_KEY_C) scene.connectivity = scene.connectivity.toggle();
                if (key == GLFW_KEY_B) {
                    PixmapBuffer.BlendMode[] modes = PixmapBuffer.BlendMode.values();
                    scene.blendMode = modes[(scene.blendMode.ordinal() + 1) % modes.length];
                }
                if (key == GLFW_KEY_R) scene.reset();
                if (key == GLFW_KEY_F9) saveScreenshot();
                if (key == GLFW_KEY_ESCAPE) glfwSetWindowShouldClose(win, true);
                updateWindowTitle();
            }
        });
    }

    private void saveScreenshot() {
        try {
            java.io.File f = ReportCapture.saveFrame(mainCanvas, "frame");
            System.out.println("Screenshot disimpan: " + f.getAbsolutePath());
        } catch (Exception e) {
            System.err.println("Gagal menyimpan screenshot: " + e.getMessage());
        }
    }

    private void updateWindowTitle() {
        glfwSetWindowTitle(window, scene.title());
    }

    private void loop() {
        while (!glfwWindowShouldClose(window)) {
            scene.render(mainCanvas);
            glClear(GL_COLOR_BUFFER_BIT);
            glUseProgram(shaderProgram);
            glBindTexture(GL_TEXTURE_2D, textureId);
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, SceneRenderer.RASTER_W, SceneRenderer.RASTER_H, 0,
                    GL_RGBA, GL_UNSIGNED_BYTE, mainCanvas.toRGBAByteBuffer());
            glBindVertexArray(vao);
            glDrawArrays(GL_TRIANGLES, 0, 6);
            glfwSwapBuffers(window);
            glfwPollEvents();
        }
    }

    public static void main(String[] args) {
        new RasterDisplayApp().run();
    }
}
