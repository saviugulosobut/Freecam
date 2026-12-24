package io.github.saviugulosobut.freecam.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.saviugulosobut.freecam.FreecamClient;
import io.github.saviugulosobut.freecam.config.FreecamConfig;
import io.github.saviugulosobut.freecam.container.ContainerEntry;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fStack;

import java.util.ArrayList;
import java.util.List;

public final class ContainerEspRenderer {
    private static final int MAX_LABELS = 100;
    /** Só os alvos mais próximos ganham linha, para não cobrir a tela. */
    private static final int MAX_TRACERS = 100;
    /** Pares de cantos (bits: 1 = x máx, 2 = y máx, 4 = z máx). */
    private static final int[][] EDGES = {
            {0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}
    };
    private static final int[][] FACES = {
            {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 2, 3, 1}, {4, 5, 7, 6}, {0, 4, 6, 2}, {1, 3, 7, 5}
    };

    private ContainerEspRenderer() {
    }

    private static boolean shown(ContainerEntry e, FreecamConfig config, Vec3 camera) {
        double max = config.espMaxDistance;
        return config.espCategories[e.type().ordinal()]
                && e.box().getCenter().distanceToSqr(camera) <= max * max;
    }

    public static void renderWorld(WorldRenderContext context, List<ContainerEntry> entries) {
        FreecamConfig config = FreecamClient.config();
        if (!config.espEnabled || entries.isEmpty()) {
            return;
        }
        Vec3 camera = context.camera().getPosition();
        // Tamanho de um pixel no mundo a 1 bloco de distância: mantém a espessura constante na tela.
        double pixel = 2.0 / (context.projectionMatrix().m11() * Minecraft.getInstance().getWindow().getHeight());

        Matrix4fStack stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.identity();
        stack.mul(context.positionMatrix());
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        if (config.throughWalls) {
            RenderSystem.disableDepthTest();
        } else {
            RenderSystem.enableDepthTest();
        }
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);

        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        // Ponto logo à frente da câmera: é onde fica a mira, de onde saem as linhas.
        Vec3 crosshair = new Vec3(context.camera().getLookVector()).scale(0.5);
        int tracers = 0;
        Vec3[] corners = new Vec3[8];
        for (ContainerEntry entry : entries) {
            if (!shown(entry, config, camera)) {
                continue;
            }
            AABB b = entry.box().move(-camera.x, -camera.y, -camera.z);
            for (int i = 0; i < 8; i++) {
                corners[i] = new Vec3((i & 1) == 0 ? b.minX : b.maxX,
                        (i & 2) == 0 ? b.minY : b.maxY, (i & 4) == 0 ? b.minZ : b.maxZ);
            }
            int rgb = config.colors[entry.type().ordinal()];
            if (!config.outlineOnly && config.fillOpacity > 0) {
                int fill = argb(rgb, config.fillOpacity);
                for (int[] face : FACES) {
                    for (int index : face) {
                        vertex(buffer, corners[index], fill);
                    }
                }
            }
            int line = argb(rgb, config.lineOpacity);
            for (int[] edge : EDGES) {
                edge(buffer, corners[edge[0]], corners[edge[1]], pixel * config.lineThickness * 0.5, line);
            }
            if (config.tracers && tracers < MAX_TRACERS) {
                edge(buffer, crosshair, b.getCenter(), pixel * 0.5, line);
                tracers++;
            }
        }
        MeshData mesh = buffer.build();
        if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
        }

        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        stack.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    /** Aresta como quadrilátero voltado para a câmera (a câmera está na origem). */
    private static void edge(BufferBuilder buffer, Vec3 a, Vec3 b, double halfPixel, int color) {
        Vec3 side = b.subtract(a).cross(a.add(b).scale(0.5)).normalize();
        Vec3 sa = side.scale(halfPixel * a.length());
        Vec3 sb = side.scale(halfPixel * b.length());
        vertex(buffer, a.add(sa), color);
        vertex(buffer, a.subtract(sa), color);
        vertex(buffer, b.subtract(sb), color);
        vertex(buffer, b.add(sb), color);
    }

    private static void vertex(BufferBuilder buffer, Vec3 p, int color) {
        buffer.addVertex((float) p.x, (float) p.y, (float) p.z).setColor(color);
    }

    private static int argb(int rgb, float alpha) {
        return (Math.round(alpha * 255) << 24) | (rgb & 0xFFFFFF);
    }

    public static void renderLabels(GuiGraphics graphics, List<ContainerEntry> entries) {
        FreecamConfig config = FreecamClient.config();
        if (!config.espEnabled || !(config.showNames || config.showDistances) || !ScreenProjector.isValid()) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        Vec3 camera = ScreenProjector.camera();
        float scale = config.textScale;
        float[] point = new float[2];
        List<float[]> placed = new ArrayList<>();
        for (ContainerEntry entry : entries) {
            if (placed.size() >= MAX_LABELS) {
                break;
            }
            if (!shown(entry, config, camera) || (!config.throughWalls && !entry.visible())) {
                continue;
            }
            Vec3 top = new Vec3(entry.box().getCenter().x, entry.box().maxY + 0.2, entry.box().getCenter().z);
            if (!ScreenProjector.project(top, graphics.guiWidth(), graphics.guiHeight(), point)) {
                continue;
            }
            StringBuilder text = new StringBuilder();
            if (config.showNames) {
                text.append(entry.name());
            }
            if (config.showDistances) {
                text.append(text.isEmpty() ? "" : " ").append(Math.round(entry.box().getCenter().distanceTo(camera))).append('m');
            }
            String label = text.toString();
            float w = client.font.width(label) * scale;
            float h = 9 * scale;
            float x = point[0] - w / 2;
            float y = point[1] - h;
            if (x + w < 0 || x > graphics.guiWidth() || y + h < 0 || y > graphics.guiHeight()
                    || overlaps(placed, x, y, w, h)) {
                continue;
            }
            placed.add(new float[]{x, y, w, h});
            graphics.pose().pushPose();
            graphics.pose().translate(x, y, 0);
            graphics.pose().scale(scale, scale, 1);
            graphics.drawString(client.font, label, 0, 0, 0xFF000000 | config.colors[entry.type().ordinal()]);
            graphics.pose().popPose();
        }
    }

    private static boolean overlaps(List<float[]> placed, float x, float y, float w, float h) {
        for (float[] r : placed) {
            if (x < r[0] + r[2] && x + w > r[0] && y < r[1] + r[3] && y + h > r[1]) {
                return true;
            }
        }
        return false;
    }
}
