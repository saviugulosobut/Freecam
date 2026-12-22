package io.github.saviugulosobut.freecam;

import io.github.saviugulosobut.freecam.config.FreecamConfig;
import io.github.saviugulosobut.freecam.freecam.MovementMath;
import io.github.saviugulosobut.freecam.radar.RadarMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MathTest {
    private static final double EPS = 1e-6;

    @Test
    void diagonalMovementIsNormalized() {
        double[] d = MovementMath.direction(1, 1, 1, 37f);
        assertEquals(1.0, Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]), EPS);
    }

    @Test
    void forwardAtYawZeroPointsSouthAndLeftPointsEast() {
        double[] forward = MovementMath.direction(1, 0, 0, 0f);
        assertEquals(1.0, forward[2], EPS);
        double[] left = MovementMath.direction(0, 1, 0, 0f);
        assertEquals(1.0, left[0], EPS);
    }

    @Test
    void noInputMeansNoMovement() {
        double[] d = MovementMath.direction(0, 0, 0, 90f);
        assertEquals(0.0, Math.abs(d[0]) + Math.abs(d[1]) + Math.abs(d[2]), EPS);
    }

    @Test
    void smoothingFactorStaysBetweenZeroAndOne() {
        double f = MovementMath.smoothing(10, 0.016);
        assertTrue(f > 0 && f < 1);
        assertEquals(0.0, MovementMath.smoothing(10, 0), EPS);
    }

    @Test
    void radarPointStaysInsideMargins() {
        for (int deg = 0; deg < 360; deg += 15) {
            double a = Math.toRadians(deg);
            float[] p = RadarMath.edgePoint(Math.sin(a), Math.cos(a), 320, 240, 20);
            assertTrue(p[0] >= 20 - 0.01 && p[0] <= 300.01);
            assertTrue(p[1] >= 20 - 0.01 && p[1] <= 220.01);
        }
    }

    @Test
    void radarDirectionBehindCameraDefaultsDown() {
        float[] p = RadarMath.edgePoint(0, 0, 320, 240, 20);
        assertEquals(160f, p[0], 0.01);
        assertEquals(220f, p[1], 0.01);
    }

    @Test
    void configClampsInvalidValues() {
        FreecamConfig c = new FreecamConfig();
        c.speed = 9999;
        c.espMaxDistance = -5;
        c.textScale = Float.NaN;
        c.colors = null;
        c.sanitize();
        assertEquals(100.0, c.speed, EPS);
        assertEquals(8, c.espMaxDistance);
        assertEquals(1.0f, c.textScale, 0.001);
        assertEquals(FreecamConfig.DEFAULT_COLORS.length, c.colors.length);
    }
}
