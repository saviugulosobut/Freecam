package io.github.saviugulosobut.freecam.render;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Guarda as matrizes do último quadro para posicionar textos e radar no HUD. */
public final class ScreenProjector {
    private static final Matrix4f VIEW = new Matrix4f();
    private static final Matrix4f COMBINED = new Matrix4f();
    private static final Vector4f TEMP = new Vector4f();
    private static Vec3 camera = Vec3.ZERO;
    private static boolean valid;

    private ScreenProjector() {
    }

    public static void capture(WorldRenderContext context) {
        VIEW.set(context.positionMatrix());
        COMBINED.set(context.projectionMatrix()).mul(VIEW);
        camera = context.camera().getPosition();
        valid = true;
    }

    public static void invalidate() {
        valid = false;
    }

    public static boolean isValid() {
        return valid;
    }

    public static Vec3 camera() {
        return camera;
    }

    /** Escreve {x, y} em out; retorna false se o ponto estiver atrás da câmera. */
    public static boolean project(Vec3 point, int width, int height, float[] out) {
        TEMP.set((float) (point.x - camera.x), (float) (point.y - camera.y), (float) (point.z - camera.z), 1f);
        COMBINED.transform(TEMP);
        if (TEMP.w <= 0.05f) {
            return false;
        }
        out[0] = (TEMP.x / TEMP.w + 1f) * 0.5f * width;
        out[1] = (1f - TEMP.y / TEMP.w) * 0.5f * height;
        return true;
    }

    /** Direção no espaço da câmera: x para a direita, y para cima. */
    public static void viewDirection(Vec3 point, float[] out) {
        TEMP.set((float) (point.x - camera.x), (float) (point.y - camera.y), (float) (point.z - camera.z), 0f);
        VIEW.transform(TEMP);
        out[0] = TEMP.x;
        out[1] = TEMP.y;
    }
}
