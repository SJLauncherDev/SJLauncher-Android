package com.eka.sjlauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.opengl.Matrix;
import android.view.MotionEvent;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class StevePreviewView extends GLSurfaceView {

    private final ModelRenderer renderer;

    private float lastX;
    private float lastY;

    public StevePreviewView(Context context) {
        super(context);

        setEGLContextClientVersion(2);

        renderer = new ModelRenderer(context, this);

        setRenderer(renderer);

        setRenderMode(RENDERMODE_CONTINUOUSLY);
    }

    public void setSkinUri(Uri uri) {
        if (uri != null) {
            renderer.loadSkin(uri);
        }
    }

    public void setAlexModel(boolean alex) {
        renderer.setAlex(alex);
    }

    public void resetSkin() {
        renderer.resetSkin();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {

        float x = event.getX();
        float y = event.getY();

        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            lastX = x;
            lastY = y;
            return true;
        }

        if (event.getAction() == MotionEvent.ACTION_MOVE) {

            renderer.rotateY += (x - lastX) * 0.7f;
            renderer.rotateX += (y - lastY) * 0.5f;

            lastX = x;
            lastY = y;

            return true;
        }

        return true;
    }

    private static class ModelRenderer
            implements GLSurfaceView.Renderer {

        private final Context context;
        private final GLSurfaceView surfaceView;

        private int program;
        private int texture;

        private int positionHandle;
        private int uvHandle;
        private int matrixHandle;
        private int textureHandle;

        private FloatBuffer vertexBuffer;
        private int vertexCount;

        private final float[] projection = new float[16];
        private final float[] view = new float[16];
        private final float[] model = new float[16];
        private final float[] mv = new float[16];
        private final float[] mvp = new float[16];

        volatile float rotateY = 25f;
        volatile float rotateX = -10f;

        private volatile boolean alex = false;

        private Bitmap currentSkin;

        ModelRenderer(
                Context context,
                GLSurfaceView surfaceView) {

            this.context = context.getApplicationContext();
            this.surfaceView = surfaceView;
        }

        @Override
        public void onSurfaceCreated(
                GL10 gl,
                EGLConfig config) {

            GLES20.glClearColor(
                    0.025f,
                    0.07f,
                    0.13f,
                    1f
            );

            GLES20.glEnable(GLES20.GL_DEPTH_TEST);
            GLES20.glDisable(GLES20.GL_CULL_FACE);

            String vertex =
                    "attribute vec3 aPosition;" +
                    "attribute vec2 aUV;" +
                    "uniform mat4 uMVP;" +
                    "varying vec2 vUV;" +
                    "void main() {" +
                    "gl_Position = uMVP * vec4(aPosition,1.0);" +
                    "vUV = aUV;" +
                    "}";

            String fragment =
                    "precision mediump float;" +
                    "uniform sampler2D uTexture;" +
                    "varying vec2 vUV;" +
                    "void main() {" +
                    "gl_FragColor = texture2D(uTexture,vUV);" +
                    "}";

            program = createProgram(vertex, fragment);

            positionHandle =
                    GLES20.glGetAttribLocation(
                            program,
                            "aPosition"
                    );

            uvHandle =
                    GLES20.glGetAttribLocation(
                            program,
                            "aUV"
                    );

            matrixHandle =
                    GLES20.glGetUniformLocation(
                            program,
                            "uMVP"
                    );

            textureHandle =
                    GLES20.glGetUniformLocation(
                            program,
                            "uTexture"
                    );

            buildModel();

            if (currentSkin == null ||
                    currentSkin.isRecycled()) {

                currentSkin = createDefaultSkin();
            }

            uploadTexture(currentSkin);
        }

        @Override
        public void onSurfaceChanged(
                GL10 gl,
                int width,
                int height) {

            GLES20.glViewport(0, 0, width, height);

            float ratio =
                    (float) width / Math.max(height, 1);

            Matrix.frustumM(
                    projection,
                    0,
                    -ratio,
                    ratio,
                    -1.5f,
                    1.5f,
                    3f,
                    30f
            );
        }

        @Override
        public void onDrawFrame(GL10 gl) {

            GLES20.glClear(
                    GLES20.GL_COLOR_BUFFER_BIT |
                    GLES20.GL_DEPTH_BUFFER_BIT
            );

            if (program == 0 ||
                    vertexBuffer == null ||
                    texture == 0) {
                return;
            }

            GLES20.glUseProgram(program);

            Matrix.setLookAtM(
                    view,
                    0,
                    0f, 0f, 10f,
                    0f, 0f, 0f,
                    0f, 1f, 0f
            );

            Matrix.setIdentityM(model, 0);

            Matrix.rotateM(
                    model,
                    0,
                    rotateY,
                    0f, 1f, 0f
            );

            Matrix.rotateM(
                    model,
                    0,
                    rotateX,
                    1f, 0f, 0f
            );

            Matrix.multiplyMM(
                    mv,
                    0,
                    view,
                    0,
                    model,
                    0
            );

            Matrix.multiplyMM(
                    mvp,
                    0,
                    projection,
                    0,
                    mv,
                    0
            );

            GLES20.glUniformMatrix4fv(
                    matrixHandle,
                    1,
                    false,
                    mvp,
                    0
            );

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);

            GLES20.glBindTexture(
                    GLES20.GL_TEXTURE_2D,
                    texture
            );

            GLES20.glUniform1i(textureHandle, 0);

            GLES20.glEnableVertexAttribArray(positionHandle);
            GLES20.glEnableVertexAttribArray(uvHandle);

            vertexBuffer.position(0);

            GLES20.glVertexAttribPointer(
                    positionHandle,
                    3,
                    GLES20.GL_FLOAT,
                    false,
                    20,
                    vertexBuffer
            );

            vertexBuffer.position(3);

            GLES20.glVertexAttribPointer(
                    uvHandle,
                    2,
                    GLES20.GL_FLOAT,
                    false,
                    20,
                    vertexBuffer
            );

            GLES20.glDrawArrays(
                    GLES20.GL_TRIANGLES,
                    0,
                    vertexCount
            );

            GLES20.glDisableVertexAttribArray(positionHandle);
            GLES20.glDisableVertexAttribArray(uvHandle);
        }

        private void buildModel() {

            ArrayList<Float> data = new ArrayList<>();

            // Head
            addCube(
                    data,
                    -0.5f, 1.5f, -0.5f,
                     0.5f, 2.5f,  0.5f,
                    8, 8,
                    0, 8,
                    8, 8,
                    16, 8,
                    24, 8,
                    8, 0,
                    16, 0
            );

            // Body
            addCube(
                    data,
                    -0.5f, 0.0f, -0.25f,
                     0.5f, 1.5f,  0.25f,
                    8, 12,
                    20, 20,
                    28, 20,
                    16, 20,
                    28, 20,
                    20, 16,
                    28, 16
            );

            float armWidth = alex ? 0.1875f : 0.25f;

            // Right arm
            addCube(
                    data,
                    -0.5f - armWidth, 0f, -0.25f,
                    -0.5f, 1.5f, 0.25f,
                    alex ? 3 : 4, 12,
                    44, 20,
                    52, 20,
                    40, 20,
                    48, 20,
                    44, 16,
                    48, 16
            );

            // Left arm
            addCube(
                    data,
                    0.5f, 0f, -0.25f,
                    0.5f + armWidth, 1.5f, 0.25f,
                    alex ? 3 : 4, 12,
                    36, 52,
                    44, 52,
                    32, 52,
                    40, 52,
                    36, 48,
                    40, 48
            );

            // Right leg
            addCube(
                    data,
                    -0.5f, -1.5f, -0.25f,
                    0f, 0f, 0.25f,
                    4, 12,
                    20, 52,
                    28, 52,
                    16, 52,
                    24, 52,
                    20, 48,
                    24, 48
            );

            // Left leg
            addCube(
                    data,
                    0f, -1.5f, -0.25f,
                    0.5f, 0f, 0.25f,
                    4, 12,
                    4, 52,
                    12, 52,
                    0, 52,
                    8, 52,
                    4, 48,
                    8, 48
            );

            float[] vertices = new float[data.size()];

            for (int i = 0; i < data.size(); i++) {
                vertices[i] = data.get(i);
            }

            ByteBuffer buffer = ByteBuffer.allocateDirect(
                    vertices.length * 4
            );

            buffer.order(ByteOrder.nativeOrder());

            vertexBuffer = buffer.asFloatBuffer();

            vertexBuffer.put(vertices);
            vertexBuffer.position(0);

            vertexCount = vertices.length / 5;
        }

        private void addCube(
                ArrayList<Float> out,
                float x1, float y1, float z1,
                float x2, float y2, float z2,
                int width, int height,
                int frontU, int frontV,
                int backU, int backV,
                int rightU, int rightV,
                int leftU, int leftV,
                int topU, int topV,
                int bottomU, int bottomV) {

            face(
                    out,
                    x1,y1,z2, x2,y1,z2,
                    x1,y2,z2, x2,y2,z2,
                    frontU, frontV,
                    width, height
            );

            face(
                    out,
                    x2,y1,z1, x1,y1,z1,
                    x2,y2,z1, x1,y2,z1,
                    backU, backV,
                    width, height
            );

            face(
                    out,
                    x2,y1,z2, x2,y1,z1,
                    x2,y2,z2, x2,y2,z1,
                    rightU, rightV,
                    width / 2, height
            );

            face(
                    out,
                    x1,y1,z1, x1,y1,z2,
                    x1,y2,z1, x1,y2,z2,
                    leftU, leftV,
                    width / 2, height
            );

            face(
                    out,
                    x1,y2,z2, x2,y2,z2,
                    x1,y2,z1, x2,y2,z1,
                    topU, topV,
                    width, width / 2
            );

            face(
                    out,
                    x1,y1,z1, x2,y1,z1,
                    x1,y1,z2, x2,y1,z2,
                    bottomU, bottomV,
                    width, width / 2
            );
        }

        private void face(
                ArrayList<Float> out,
                float x1, float y1, float z1,
                float x2, float y2, float z2,
                float x3, float y3, float z3,
                float x4, float y4, float z4,
                int u, int v, int w, int h) {

            float u1 = u / 64f;
            float u2 = (u + w) / 64f;

            float v1 = 1f - (v + h) / 64f;
            float v2 = 1f - v / 64f;

            vertex(out, x1,y1,z1,u1,v1);
            vertex(out, x2,y2,z2,u2,v1);
            vertex(out, x3,y3,z3,u1,v2);

            vertex(out, x2,y2,z2,u2,v1);
            vertex(out, x4,y4,z4,u2,v2);
            vertex(out, x3,y3,z3,u1,v2);
        }

        private void vertex(
                ArrayList<Float> out,
                float x, float y, float z,
                float u, float v) {

            out.add(x);
            out.add(y);
            out.add(z);
            out.add(u);
            out.add(v);
        }

        void setAlex(boolean value) {

            alex = value;

            surfaceView.queueEvent(() -> {
                buildModel();
            });
        }

        void loadSkin(Uri uri) {

            new Thread(() -> {

                Bitmap bitmap = null;

                try {

                    InputStream input =
                            context.getContentResolver()
                                    .openInputStream(uri);

                    if (input == null) {
                        return;
                    }

                    try {
                        bitmap = BitmapFactory.decodeStream(input);
                    } finally {
                        input.close();
                    }

                    if (bitmap == null) {
                        return;
                    }

                    if (bitmap.getWidth() != 64 ||
                            bitmap.getHeight() != 64) {

                        bitmap.recycle();
                        return;
                    }

                    Bitmap finalBitmap = bitmap;

                    surfaceView.queueEvent(() -> {

                        if (currentSkin != null &&
                                currentSkin != finalBitmap &&
                                !currentSkin.isRecycled()) {
                            currentSkin.recycle();
                        }

                        currentSkin = finalBitmap;

                        uploadTexture(finalBitmap);
                    });

                } catch (Exception e) {
                    e.printStackTrace();
                }

            }).start();
        }

        void resetSkin() {

            surfaceView.queueEvent(() -> {

                Bitmap defaultSkin = createDefaultSkin();

                if (currentSkin != null &&
                        !currentSkin.isRecycled()) {
                    currentSkin.recycle();
                }

                currentSkin = defaultSkin;

                uploadTexture(defaultSkin);
            });
        }

        // Load Steve PNG from assets
        private Bitmap createDefaultSkin() {

            Bitmap bitmap = null;

            try {

                InputStream input =
                        context.getAssets().open("steve.png");

                try {
                    bitmap = BitmapFactory.decodeStream(input);
                } finally {
                    input.close();
                }

                if (bitmap != null &&
                        bitmap.getWidth() == 64 &&
                        bitmap.getHeight() == 64) {

                    return bitmap;
                }

                if (bitmap != null) {
                    bitmap.recycle();
                    bitmap = null;
                }

            } catch (Exception e) {

                android.util.Log.e(
                        "SJLauncher",
                        "Unable to load assets/steve.png",
                        e
                );
            }

            // Fallback if asset is missing or invalid
            return createFallbackSkin();
        }

        private Bitmap createFallbackSkin() {

            Bitmap bitmap = Bitmap.createBitmap(
                    64,
                    64,
                    Bitmap.Config.ARGB_8888
            );

            bitmap.eraseColor(0xFF4B8CC7);

            android.graphics.Canvas canvas =
                    new android.graphics.Canvas(bitmap);

            android.graphics.Paint paint =
                    new android.graphics.Paint();

            paint.setColor(0xFFB77A50);
            canvas.drawRect(8, 8, 16, 16, paint);

            paint.setColor(0xFF3B65A0);
            canvas.drawRect(20, 20, 28, 32, paint);

            paint.setColor(0xFF315B91);
            canvas.drawRect(44, 20, 48, 32, paint);

            paint.setColor(0xFF263D68);
            canvas.drawRect(20, 52, 24, 64, paint);

            return bitmap;
        }

        private void uploadTexture(Bitmap bitmap) {

            if (bitmap == null || bitmap.isRecycled()) {
                return;
            }

            if (texture != 0) {

                int[] old = {texture};

                GLES20.glDeleteTextures(
                        1,
                        old,
                        0
                );
            }

            int[] ids = new int[1];

            GLES20.glGenTextures(1, ids, 0);

            texture = ids[0];

            GLES20.glBindTexture(
                    GLES20.GL_TEXTURE_2D,
                    texture
            );

            GLES20.glTexParameteri(
                    GLES20.GL_TEXTURE_2D,
                    GLES20.GL_TEXTURE_MIN_FILTER,
                    GLES20.GL_NEAREST
            );

            GLES20.glTexParameteri(
                    GLES20.GL_TEXTURE_2D,
                    GLES20.GL_TEXTURE_MAG_FILTER,
                    GLES20.GL_NEAREST
            );

            GLES20.glTexParameteri(
                    GLES20.GL_TEXTURE_2D,
                    GLES20.GL_TEXTURE_WRAP_S,
                    GLES20.GL_CLAMP_TO_EDGE
            );

            GLES20.glTexParameteri(
                    GLES20.GL_TEXTURE_2D,
                    GLES20.GL_TEXTURE_WRAP_T,
                    GLES20.GL_CLAMP_TO_EDGE
            );

            GLUtils.texImage2D(
                    GLES20.GL_TEXTURE_2D,
                    0,
                    bitmap,
                    0
            );
        }

        private int createShader(
                int type,
                String source) {

            int shader = GLES20.glCreateShader(type);

            GLES20.glShaderSource(shader, source);

            GLES20.glCompileShader(shader);

            int[] status = new int[1];

            GLES20.glGetShaderiv(
                    shader,
                    GLES20.GL_COMPILE_STATUS,
                    status,
                    0
            );

            if (status[0] == 0) {

                String error =
                        GLES20.glGetShaderInfoLog(shader);

                GLES20.glDeleteShader(shader);

                throw new RuntimeException(error);
            }

            return shader;
        }

        private int createProgram(
                String vertex,
                String fragment) {

            int vs = createShader(
                    GLES20.GL_VERTEX_SHADER,
                    vertex
            );

            int fs = createShader(
                    GLES20.GL_FRAGMENT_SHADER,
                    fragment
            );

            int result = GLES20.glCreateProgram();

            GLES20.glAttachShader(result, vs);
            GLES20.glAttachShader(result, fs);

            GLES20.glLinkProgram(result);

            int[] status = new int[1];

            GLES20.glGetProgramiv(
                    result,
                    GLES20.GL_LINK_STATUS,
                    status,
                    0
            );

            if (status[0] == 0) {

                String error =
                        GLES20.glGetProgramInfoLog(result);

                GLES20.glDeleteProgram(result);

                throw new RuntimeException(error);
            }

            GLES20.glDeleteShader(vs);
            GLES20.glDeleteShader(fs);

            return result;
        }
    }
}
