package io.github.saviugulosobut.freecam.skin;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.saviugulosobut.freecam.gui.SkinScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** Troca a skin do próprio jogador só neste computador, usando PNGs da pasta "skins". */
public final class SkinChanger implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("freecampro");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("freecampro", "skin_local");
    private static PlayerSkin.Model model;
    private static boolean loaded;

    public static Path folder() {
        return FabricLoader.getInstance().getGameDir().resolve("skins");
    }

    private static Path choiceFile() {
        return folder().resolve("escolhida.txt");
    }

    @Override
    public void onInitializeClient() {
        try {
            Files.createDirectories(folder());
        } catch (IOException e) {
            LOGGER.error("Não foi possível criar a pasta de skins", e);
        }
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof TitleScreen || screen instanceof PauseScreen) {
                Screens.getButtons(screen).add(Button.builder(Component.literal("Skins"),
                        b -> client.setScreen(new SkinScreen(screen))).bounds(4, 4, 60, 20).build());
            }
        });
    }

    public static List<String> list() {
        try (Stream<Path> files = Files.list(folder())) {
            return files.map(p -> p.getFileName().toString())
                    .filter(n -> n.toLowerCase(Locale.ROOT).endsWith(".png"))
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    /** Aplica a skin e lembra a escolha; retorna false se o PNG não servir. */
    public static boolean choose(String name) {
        if (!apply(name)) {
            return false;
        }
        save(name);
        return true;
    }

    public static void reset() {
        model = null;
        loaded = true;
        save("");
    }

    private static void save(String name) {
        try {
            Files.writeString(choiceFile(), name);
        } catch (IOException e) {
            LOGGER.error("Não foi possível salvar a skin escolhida", e);
        }
    }

    private static boolean apply(String name) {
        try (InputStream in = Files.newInputStream(folder().resolve(name))) {
            NativeImage image = NativeImage.read(in);
            if (image.getWidth() != 64 || image.getHeight() != 64) {
                image.close();
                return false;
            }
            // Skins de braço fino deixam essa área do braço transparente.
            boolean slim = (image.getPixelRGBA(54, 20) >>> 24) == 0;
            Minecraft.getInstance().getTextureManager().register(TEXTURE, new DynamicTexture(image));
            model = slim ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE;
            loaded = true;
            return true;
        } catch (IOException e) {
            LOGGER.error("Não foi possível ler a skin {}", name, e);
            return false;
        }
    }

    /** Devolve a skin escolhida mantendo a capa original, ou a própria original. */
    public static PlayerSkin replace(PlayerSkin original) {
        if (!loaded) {
            loaded = true;
            try {
                if (Files.exists(choiceFile())) {
                    String name = Files.readString(choiceFile()).trim();
                    if (!name.isEmpty()) {
                        apply(name);
                    }
                }
            } catch (IOException e) {
                LOGGER.error("Não foi possível ler a skin escolhida", e);
            }
        }
        if (model == null) {
            return original;
        }
        return new PlayerSkin(TEXTURE, null, original.capeTexture(), original.elytraTexture(), model, true);
    }
}
