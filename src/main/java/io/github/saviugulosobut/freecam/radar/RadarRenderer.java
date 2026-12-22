package io.github.saviugulosobut.freecam.radar;

import com.mojang.math.Axis;
import io.github.saviugulosobut.freecam.FreecamClient;
import io.github.saviugulosobut.freecam.config.FreecamConfig;
import io.github.saviugulosobut.freecam.container.ContainerEntry;
import io.github.saviugulosobut.freecam.render.ScreenProjector;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Indicadores de borda para containers fora da tela; sobrepostos são agrupados como "+N". */
public final class RadarRenderer {
    private static final int MAX_INDICATORS = 24;
    private static final int MARGIN = 14;

    private RadarRenderer() {
    }

    private static final class Indicator {
        float x;
        float y;
        float left;
        float top;
        float width;
        float height;
        int color;
        String text;
        int extra;

        boolean overlaps(Indicator o) {
            return left < o.left + o.width && left + width > o.left && top < o.top + o.height && top + height > o.top;
        }
    }

    public static void render(GuiGraphics graphics, List<ContainerEntry> entries) {
        FreecamConfig config = FreecamClient.config();
        if (!config.radarEnabled || !ScreenProjector.isValid()) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        Vec3 camera = ScreenProjector.camera();
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        float size = config.radarSize;
        float textScale = config.textScale * size;
        float[] temp = new float[2];
        List<Indicator> indicators = new ArrayList<>();

        for (ContainerEntry entry : entries) {
            Vec3 center = entry.box().getCenter();
            double distance = center.distanceTo(camera);
            if (!config.radarCategories[entry.type().ordinal()] || distance > config.radarMaxDistance) {
                continue;
            }
            if (ScreenProjector.project(center, width, height, temp)
                    && temp[0] >= 0 && temp[0] <= width && temp[1] >= 0 && temp[1] <= height) {
                continue;
            }
            ScreenProjector.viewDirection(center, temp);
            float[] edge = RadarMath.edgePoint(temp[0], temp[1], width, height, MARGIN);

            Indicator ind = new Indicator();
            ind.x = edge[0];
            ind.y = edge[1];
            ind.color = 0xFF000000 | config.colors[entry.type().ordinal()];
            StringBuilder text = new StringBuilder(config.radarType ? entry.type().label() : "");
            if (config.radarDistance) {
                text.append(text.isEmpty() ? "" : " ").append(Math.round(distance)).append('m');
            }
            ind.text = text.toString();
            float icon = 10 * size;
            ind.width = Math.max(icon, (font.width(ind.text) + 14) * textScale);
            ind.height = icon + 10 * textScale;
            ind.left = clamp(ind.x - ind.width / 2, 0, width - ind.width);
            ind.top = clamp(ind.y < height / 2f ? ind.y - icon / 2 : ind.y + icon / 2 - ind.height,
                    0, height - ind.height);

            Indicator collision = null;
            for (Indicator other : indicators) {
                if (ind.overlaps(other)) {
                    collision = other;
                    break;
                }
            }
            if (collision != null) {
                collision.extra++;
            } else if (indicators.size() < MAX_INDICATORS) {
                indicators.add(ind);
            }
        }

        for (Indicator ind : indicators) {
            drawMarker(graphics, ind, config.radarDirection, size, width, height);
            String text = ind.extra > 0 ? ind.text + " +" + ind.extra : ind.text;
            if (text.isEmpty()) {
                continue;
            }
            float w = font.width(text) * textScale;
            float tx = clamp(ind.x - w / 2, 1, width - w - 1);
            float ty = ind.y < height / 2f ? ind.y + 6 * size : ind.y - 6 * size - 9 * textScale;
            graphics.pose().pushPose();
            graphics.pose().translate(tx, ty, 0);
            graphics.pose().scale(textScale, textScale, 1);
            graphics.drawString(font, text, 0, 0, ind.color);
            graphics.pose().popPose();
        }
    }

    /** Seta apontando para o alvo, ou um quadrado se a direção estiver desligada. */
    private static void drawMarker(GuiGraphics graphics, Indicator ind, boolean arrow, float size, int width, int height) {
        graphics.pose().pushPose();
        graphics.pose().translate(ind.x, ind.y, 0);
        graphics.pose().scale(size, size, 1);
        if (arrow) {
            float angle = (float) Math.atan2(ind.y - height / 2f, ind.x - width / 2f);
            graphics.pose().mulPose(Axis.ZP.rotation(angle));
            for (int i = 0; i < 9; i++) {
                int half = (10 - i) / 2;
                graphics.fill(i - 4, -half, i - 3, half, ind.color);
            }
        } else {
            graphics.fill(-3, -3, 3, 3, ind.color);
        }
        graphics.pose().popPose();
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(Math.max(min, max), v));
    }
}
