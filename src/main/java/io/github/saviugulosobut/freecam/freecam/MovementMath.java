package io.github.saviugulosobut.freecam.freecam;

/** Matemática pura de movimento (sem dependências do Minecraft, testável). */
public final class MovementMath {
    private MovementMath() {
    }

    /** Vetor unitário {x, y, z} no mundo; forward/left/up em [-1, 1], yaw em graus. */
    public static double[] direction(double forward, double left, double up, float yaw) {
        double rad = Math.toRadians(yaw);
        double sin = Math.sin(rad);
        double cos = Math.cos(rad);
        double x = left * cos - forward * sin;
        double z = forward * cos + left * sin;
        double length = Math.sqrt(x * x + up * up + z * z);
        if (length < 1.0e-9) {
            return new double[]{0, 0, 0};
        }
        return new double[]{x / length, up / length, z / length};
    }

    /** Fator de interpolação independente do FPS. */
    public static double smoothing(double rate, double seconds) {
        return 1.0 - Math.exp(-rate * seconds);
    }
}
