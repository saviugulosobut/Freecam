package io.github.saviugulosobut.freecam.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Configurações persistidas em JSON. Os índices dos vetores seguem a ordem de ContainerType. */
public final class FreecamConfig {
    public static final int[] DEFAULT_COLORS = {
            0xFFAA00, 0xFFFF55, 0xFF5555, 0xAA55FF, 0xFF55FF, 0x55FF55, 0x55FFFF, 0xFFFFFF
    };
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    // Freecam
    public double speed = 12.0;
    public double verticalSpeed = 1.0;
    public double sensitivity = 1.0;
    public boolean acceleration = true;
    public double accelerationRate = 10.0;
    public double boostMultiplier = 3.0;
    public double slowMultiplier = 0.3;
    public boolean disableOnDamage = true;
    public boolean showHud = true;
    public boolean scrollChangesSpeed = true;

    // ESP
    public boolean espEnabled = false;
    public boolean[] espCategories = allTrue();
    /** IDs dos blocos escolhidos pelo jogador, ex.: "minecraft:diamond_ore". */
    public List<String> customBlocks = new ArrayList<>();
    public boolean throughWalls = true;
    /** Linhas da mira até os alvos. */
    public boolean tracers = true;
    public int espMaxDistance = 96;
    public int scanInterval = 10;
    public int maxContainers = 512;

    // Radar
    public boolean radarEnabled = false;
    public boolean[] radarCategories = allTrue();
    public boolean radarDirection = true;
    public boolean radarDistance = true;
    public boolean radarType = true;
    public float radarSize = 1.0f;
    public int radarMaxDistance = 128;

    // Visual
    public int[] colors = DEFAULT_COLORS.clone();
    public float lineOpacity = 0.9f;
    public float fillOpacity = 0.15f;
    public float lineThickness = 2.0f;
    public boolean outlineOnly = false;
    public boolean showNames = true;
    public boolean showDistances = true;
    public float textScale = 1.0f;

    private static boolean[] allTrue() {
        boolean[] values = new boolean[DEFAULT_COLORS.length];
        Arrays.fill(values, true);
        return values;
    }

    /** Corrige valores ausentes ou fora do intervalo (arquivo editado à mão). */
    public void sanitize() {
        speed = clamp(speed, 1, 100, 12);
        verticalSpeed = clamp(verticalSpeed, 0.1, 3, 1);
        sensitivity = clamp(sensitivity, 0.1, 3, 1);
        accelerationRate = clamp(accelerationRate, 1, 30, 10);
        boostMultiplier = clamp(boostMultiplier, 1, 10, 3);
        slowMultiplier = clamp(slowMultiplier, 0.05, 1, 0.3);
        espMaxDistance = (int) clamp(espMaxDistance, 8, 256, 96);
        radarMaxDistance = (int) clamp(radarMaxDistance, 8, 256, 128);
        scanInterval = (int) clamp(scanInterval, 2, 40, 10);
        maxContainers = (int) clamp(maxContainers, 32, 2048, 512);
        radarSize = (float) clamp(radarSize, 0.5, 2, 1);
        lineOpacity = (float) clamp(lineOpacity, 0.1, 1, 0.9);
        fillOpacity = (float) clamp(fillOpacity, 0, 0.8, 0.15);
        lineThickness = (float) clamp(lineThickness, 1, 6, 2);
        textScale = (float) clamp(textScale, 0.5, 2, 1);
        espCategories = fit(espCategories);
        radarCategories = fit(radarCategories);
        if (customBlocks == null) {
            customBlocks = new ArrayList<>();
        }
        if (colors == null || colors.length != DEFAULT_COLORS.length) {
            int[] result = DEFAULT_COLORS.clone();
            if (colors != null) {
                System.arraycopy(colors, 0, result, 0, Math.min(colors.length, result.length));
            }
            colors = result;
        }
    }

    private static boolean[] fit(boolean[] values) {
        if (values != null && values.length == DEFAULT_COLORS.length) {
            return values;
        }
        boolean[] result = allTrue();
        if (values != null) {
            System.arraycopy(values, 0, result, 0, Math.min(values.length, result.length));
        }
        return result;
    }

    private static double clamp(double v, double min, double max, double fallback) {
        if (!Double.isFinite(v)) {
            return fallback;
        }
        return Math.max(min, Math.min(max, v));
    }

    /** Carrega o arquivo; se estiver corrompido, guarda uma cópia .bak e usa os padrões. */
    public static FreecamConfig load(Path file) throws IOException {
        if (!Files.exists(file)) {
            return new FreecamConfig();
        }
        try {
            FreecamConfig config = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), FreecamConfig.class);
            if (config == null) {
                config = new FreecamConfig();
            }
            config.sanitize();
            return config;
        } catch (com.google.gson.JsonParseException e) {
            Files.copy(file, file.resolveSibling(file.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
            throw new IOException("Configuração inválida (cópia salva em .bak)", e);
        }
    }

    public void save(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(temp, GSON.toJson(this), StandardCharsets.UTF_8);
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
