package io.github.saviugulosobut.freecam.skin;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.stream.Stream;

/** Envia um PNG da pasta "skins" para a conta do jogador pela API oficial do Minecraft. */
public final class SkinChanger implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("freecampro");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("freecampro", "skin_nova");
    /** O token da conta só é enviado para este endereço oficial. */
    private static final String API = "https://api.minecraftservices.com/minecraft/profile";
    private static final String BACKUP = "minha-skin-antiga.png";
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
    private static PlayerSkin.Model model;
    private static boolean busy;

    public static Path folder() {
        return FabricLoader.getInstance().getGameDir().resolve("skins");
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

    /** Troca a skin da conta em segundo plano; o resultado chega em status, na thread do jogo. */
    public static void choose(String name, Consumer<String> status) {
        if (busy) {
            status.accept("Espere o envio anterior terminar");
            return;
        }
        byte[] png;
        boolean slim;
        try {
            png = Files.readAllBytes(folder().resolve(name));
            try (NativeImage image = NativeImage.read(new ByteArrayInputStream(png))) {
                if (image.getWidth() != 64 || image.getHeight() != 64) {
                    status.accept("Não deu: precisa ser PNG 64x64");
                    return;
                }
                // Skins de braço fino deixam essa área do braço transparente.
                slim = (image.getPixelRGBA(54, 20) >>> 24) == 0;
            }
        } catch (IOException e) {
            LOGGER.error("Não foi possível ler a skin {}", name, e);
            status.accept("Não consegui ler o arquivo");
            return;
        }
        Minecraft client = Minecraft.getInstance();
        String token = client.getUser().getAccessToken();
        busy = true;
        status.accept("Enviando...");
        CompletableFuture.runAsync(() -> {
            String error = upload(token, png, slim);
            client.execute(() -> {
                busy = false;
                if (error == null) {
                    preview(png, slim);
                    status.accept("Skin da conta trocada! Reentre no servidor");
                } else {
                    status.accept(error);
                }
            });
        });
    }

    /** Retorna null se deu certo, ou a mensagem de erro. */
    private static String upload(String token, byte[] png, boolean slim) {
        try {
            HttpResponse<String> profile = HTTP.send(request(API, token).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            if (profile.statusCode() != 200) {
                return message(profile.statusCode());
            }
            // Sem cópia da skin antiga, não troca.
            backup(profile.body());

            String boundary = "freecampro" + System.nanoTime();
            String head = "--" + boundary + "\r\nContent-Disposition: form-data; name=\"variant\"\r\n\r\n"
                    + (slim ? "slim" : "classic")
                    + "\r\n--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"skin.png\""
                    + "\r\nContent-Type: image/png\r\n\r\n";
            String tail = "\r\n--" + boundary + "--\r\n";
            HttpRequest post = request(API + "/skins", token)
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .POST(HttpRequest.BodyPublishers.ofByteArrays(List.of(
                            head.getBytes(StandardCharsets.UTF_8), png, tail.getBytes(StandardCharsets.UTF_8))))
                    .build();
            int code = HTTP.send(post, HttpResponse.BodyHandlers.discarding()).statusCode();
            return code == 200 ? null : message(code);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "Envio interrompido";
        } catch (IOException | RuntimeException e) {
            LOGGER.error("Falha ao trocar a skin", e);
            return "Falha de conexão ao trocar a skin";
        }
    }

    private static HttpRequest.Builder request(String url, String token) {
        return HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + token);
    }

    /** Salva a skin ativa uma única vez, para dar para voltar depois. */
    private static void backup(String profileJson) throws IOException, InterruptedException {
        Path file = folder().resolve(BACKUP);
        JsonObject profile = JsonParser.parseString(profileJson).getAsJsonObject();
        if (Files.exists(file) || !profile.has("skins")) {
            return;
        }
        for (JsonElement element : profile.getAsJsonArray("skins")) {
            JsonObject skin = element.getAsJsonObject();
            if ("ACTIVE".equals(skin.get("state").getAsString())) {
                HttpResponse<byte[]> image = HTTP.send(
                        HttpRequest.newBuilder(URI.create(skin.get("url").getAsString())).build(),
                        HttpResponse.BodyHandlers.ofByteArray());
                if (image.statusCode() != 200) {
                    throw new IOException("Não foi possível copiar a skin atual");
                }
                Files.write(file, image.body());
            }
        }
    }

    private static String message(int code) {
        return switch (code) {
            case 401, 403 -> "Conta recusada: precisa ser original, ou reabra o jogo";
            case 429 -> "Muitas trocas seguidas, espere um pouco";
            default -> "A Mojang respondeu com erro " + code;
        };
    }

    /** Mostra a skin nova na hora, sem precisar reiniciar. */
    private static void preview(byte[] png, boolean slim) {
        try {
            NativeImage image = NativeImage.read(new ByteArrayInputStream(png));
            Minecraft.getInstance().getTextureManager().register(TEXTURE, new DynamicTexture(image));
            model = slim ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE;
        } catch (IOException e) {
            LOGGER.error("Não foi possível mostrar a skin nova", e);
        }
    }

    /** Usa a skin recém-enviada mantendo a capa; antes de qualquer troca, devolve a original. */
    public static PlayerSkin replace(PlayerSkin original) {
        if (model == null) {
            return original;
        }
        return new PlayerSkin(TEXTURE, null, original.capeTexture(), original.elytraTexture(), model, true);
    }
}
