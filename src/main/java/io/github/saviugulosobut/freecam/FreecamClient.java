package io.github.saviugulosobut.freecam;

import io.github.saviugulosobut.freecam.config.FreecamConfig;
import io.github.saviugulosobut.freecam.container.BaseFinder;
import io.github.saviugulosobut.freecam.container.ContainerCache;
import io.github.saviugulosobut.freecam.freecam.FreecamController;
import io.github.saviugulosobut.freecam.gui.ConfigScreen;
import io.github.saviugulosobut.freecam.input.KeybindManager;
import io.github.saviugulosobut.freecam.radar.RadarRenderer;
import io.github.saviugulosobut.freecam.render.ContainerEspRenderer;
import io.github.saviugulosobut.freecam.render.ScreenProjector;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;

public final class FreecamClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("freecampro");
    private static final FreecamController FREECAM = new FreecamController();
    private static final ContainerCache CONTAINERS = new ContainerCache();
    private static final BaseFinder BASES = new BaseFinder();
    private static FreecamConfig config = new FreecamConfig();
    private static KeybindManager keys;

    public static FreecamController freecam() {
        return FREECAM;
    }

    public static FreecamConfig config() {
        return config;
    }

    public static KeybindManager keys() {
        return keys;
    }

    private static Path configFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("freecampro.json");
    }

    public static void saveConfig() {
        try {
            config.save(configFile());
        } catch (IOException e) {
            LOGGER.error("Não foi possível salvar a configuração", e);
        }
    }

    @Override
    public void onInitializeClient() {
        try {
            config = FreecamConfig.load(configFile());
        } catch (IOException e) {
            LOGGER.error("Não foi possível carregar a configuração; usando padrões", e);
        }
        keys = new KeybindManager();
        CONTAINERS.register();

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
            FREECAM.disable(client);
            CONTAINERS.clear();
            ScreenProjector.invalidate();
        }));
        WorldRenderEvents.LAST.register(context -> {
            ScreenProjector.capture(context);
            ContainerEspRenderer.renderWorld(context, CONTAINERS.entries());
        });
        HudRenderCallback.EVENT.register((graphics, delta) -> renderHud(graphics));
    }

    private void tick(Minecraft client) {
        FREECAM.tick(client);
        while (keys.toggle.consumeClick()) {
            FREECAM.toggle(client);
        }
        while (keys.controlPlayer.consumeClick()) {
            FREECAM.toggleControlPlayer(client);
        }
        while (keys.esp.consumeClick()) {
            config.espEnabled = !config.espEnabled;
            saveConfig();
        }
        while (keys.radar.consumeClick()) {
            config.radarEnabled = !config.radarEnabled;
            saveConfig();
        }
        while (keys.openConfig.consumeClick()) {
            client.setScreen(new ConfigScreen(client.screen));
        }
        CONTAINERS.tick(client);
        BASES.tick(client);
    }

    private void renderHud(GuiGraphics graphics) {
        Minecraft client = Minecraft.getInstance();
        if (client.options.hideGui || client.level == null) {
            return;
        }
        ContainerEspRenderer.renderLabels(graphics, CONTAINERS.entries());
        RadarRenderer.render(graphics, CONTAINERS.entries());
        BASES.render(client, graphics);
        if (FREECAM.isActive() && config.showHud) {
            String mode = FREECAM.isControllingPlayer() ? "personagem" : "câmera";
            graphics.drawString(client.font,
                    String.format("Freecam • %s • %.1f blocos/s", mode, config.speed), 4, 4, 0xFFFFFFFF);
        }
    }
}
