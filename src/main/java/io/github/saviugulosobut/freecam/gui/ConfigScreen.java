package io.github.saviugulosobut.freecam.gui;

import io.github.saviugulosobut.freecam.FreecamClient;
import io.github.saviugulosobut.freecam.config.FreecamConfig;
import io.github.saviugulosobut.freecam.container.ContainerType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.Supplier;

/** Tela em abas com grade de duas colunas (cabe na menor resolução de GUI, 320x240). */
public final class ConfigScreen extends Screen {
    private static final String[] TABS = {"Freecam", "Container ESP", "Radar", "Visual"};
    private static final int[] PALETTE = {
            0xFFAA00, 0xFFFF55, 0xFF5555, 0xAA55FF, 0xFF55FF, 0x55FF55, 0x55FFFF, 0x5555FF, 0xFFFFFF
    };
    private static final String[] COLOR_NAMES = {
            "Laranja", "Amarelo", "Vermelho", "Roxo", "Rosa", "Verde", "Ciano", "Azul", "Branco"
    };
    /** Fala tocada ao fechar o menu (assets/freecampro/sounds/madruga.ogg). */
    private static final SimpleSoundInstance VOICE = SimpleSoundInstance.forUI(
            SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("freecampro", "madruga")),
            1.0f, 1.0f);
    private static int tab;

    private final Screen parent;
    private final List<Button> swatches = new ArrayList<>();
    private int slot;

    public ConfigScreen(Screen parent) {
        super(Component.literal("Freecam Pro"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        slot = 0;
        swatches.clear();
        int tabWidth = Math.min(100, (width - 16) / TABS.length);
        int start = (width - tabWidth * TABS.length) / 2;
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            Button button = Button.builder(Component.literal(TABS[i]), b -> {
                tab = index;
                rebuildWidgets();
            }).bounds(start + i * tabWidth, 24, tabWidth - 2, 20).build();
            button.active = tab != i;
            addRenderableWidget(button);
        }
        FreecamConfig c = FreecamClient.config();
        switch (tab) {
            case 0 -> freecamTab(c);
            case 1 -> espTab(c);
            case 2 -> radarTab(c);
            default -> visualTab(c);
        }
        addRenderableWidget(Button.builder(Component.literal("Concluir"), b -> onClose())
                .bounds(width / 2 - 75, height - 26, 150, 20).build());
    }

    private void freecamTab(FreecamConfig c) {
        toggle("Freecam ativo", () -> FreecamClient.freecam().isActive(), v -> FreecamClient.freecam().toggle(minecraft));
        slider("Velocidade", 1, 100, 1, c.speed, v -> c.speed = v);
        slider("Vel. vertical", 0.1, 3, 0.1, c.verticalSpeed, v -> c.verticalSpeed = v);
        slider("Sensibilidade", 0.1, 3, 0.1, c.sensitivity, v -> c.sensitivity = v);
        toggle("Aceleração", () -> c.acceleration, v -> c.acceleration = v);
        slider("Resposta", 1, 30, 1, c.accelerationRate, v -> c.accelerationRate = v);
        slider("Turbo (x)", 1, 10, 0.5, c.boostMultiplier, v -> c.boostMultiplier = v);
        slider("Lento (x)", 0.05, 1, 0.05, c.slowMultiplier, v -> c.slowMultiplier = v);
        toggle("Sair ao levar dano", () -> c.disableOnDamage, v -> c.disableOnDamage = v);
        toggle("Indicador na tela", () -> c.showHud, v -> c.showHud = v);
        toggle("Scroll: velocidade", () -> c.scrollChangesSpeed, v -> c.scrollChangesSpeed = v);
        place(Button.builder(Component.literal("Teclas..."),
                b -> minecraft.setScreen(new KeyBindsScreen(this, minecraft.options))));
    }

    private void espTab(FreecamConfig c) {
        toggle("ESP", () -> c.espEnabled, v -> c.espEnabled = v);
        toggle("Através de paredes", () -> c.throughWalls, v -> c.throughWalls = v);
        toggle("Linhas até alvos", () -> c.tracers, v -> c.tracers = v);
        for (ContainerType type : ContainerType.values()) {
            int i = type.ordinal();
            toggle(type.label(), () -> c.espCategories[i], v -> c.espCategories[i] = v);
        }
        place(Button.builder(Component.literal("Escolher blocos..."),
                b -> minecraft.setScreen(new BlockPickerScreen(this))));
        slider("Distância máx.", 8, 256, 8, c.espMaxDistance, v -> c.espMaxDistance = (int) v);
        slider("Atualizar (ticks)", 2, 40, 1, c.scanInterval, v -> c.scanInterval = (int) v);
        slider("Limite", 32, 2048, 32, c.maxContainers, v -> c.maxContainers = (int) v);
    }

    private void radarTab(FreecamConfig c) {
        toggle("Radar", () -> c.radarEnabled, v -> c.radarEnabled = v);
        toggle("Seta de direção", () -> c.radarDirection, v -> c.radarDirection = v);
        toggle("Distância", () -> c.radarDistance, v -> c.radarDistance = v);
        toggle("Tipo", () -> c.radarType, v -> c.radarType = v);
        slider("Tamanho", 0.5, 2, 0.1, c.radarSize, v -> c.radarSize = (float) v);
        slider("Distância máx.", 8, 256, 8, c.radarMaxDistance, v -> c.radarMaxDistance = (int) v);
        for (ContainerType type : ContainerType.values()) {
            int i = type.ordinal();
            toggle(type.label(), () -> c.radarCategories[i], v -> c.radarCategories[i] = v);
        }
    }

    private void visualTab(FreecamConfig c) {
        for (ContainerType type : ContainerType.values()) {
            int i = type.ordinal();
            Supplier<String> label = () -> type.label() + ": " + colorName(c.colors[i]);
            swatches.add(place(Button.builder(Component.literal(label.get()), b -> {
                c.colors[i] = PALETTE[(paletteIndex(c.colors[i]) + 1) % PALETTE.length];
                b.setMessage(Component.literal(label.get()));
            })));
        }
        slider("Opacidade linha", 0.1, 1, 0.05, c.lineOpacity, v -> c.lineOpacity = (float) v);
        slider("Opacidade faces", 0, 0.8, 0.05, c.fillOpacity, v -> c.fillOpacity = (float) v);
        slider("Espessura", 1, 6, 0.5, c.lineThickness, v -> c.lineThickness = (float) v);
        toggle("Só contornos", () -> c.outlineOnly, v -> c.outlineOnly = v);
        toggle("Nomes (ESP)", () -> c.showNames, v -> c.showNames = v);
        toggle("Distâncias (ESP)", () -> c.showDistances, v -> c.showDistances = v);
        slider("Tamanho do texto", 0.5, 2, 0.1, c.textScale, v -> c.textScale = (float) v);
    }

    private static int paletteIndex(int color) {
        for (int i = 0; i < PALETTE.length; i++) {
            if (PALETTE[i] == color) {
                return i;
            }
        }
        return -1;
    }

    private static String colorName(int color) {
        int i = paletteIndex(color);
        return i < 0 ? String.format("#%06X", color) : COLOR_NAMES[i];
    }

    private int columnWidth() {
        return Math.min(154, (width - 16) / 2);
    }

    private int nextX() {
        return slot % 2 == 0 ? width / 2 - columnWidth() - 2 : width / 2 + 2;
    }

    private int nextY() {
        // Comprime o espaçamento em telas baixas para caber 8 linhas.
        return 50 + slot / 2 * Math.max(20, Math.min(22, (height - 80) / 8));
    }

    private Button place(Button.Builder builder) {
        Button button = builder.bounds(nextX(), nextY(), columnWidth(), 20).build();
        slot++;
        return addRenderableWidget(button);
    }

    private void toggle(String label, BooleanSupplier getter, Consumer<Boolean> setter) {
        Supplier<Component> text = () -> Component.literal(label + ": " + (getter.getAsBoolean() ? "SIM" : "NÃO"));
        place(Button.builder(text.get(), b -> {
            setter.accept(!getter.getAsBoolean());
            b.setMessage(text.get());
        }));
    }

    private void slider(String label, double min, double max, double step, double current, DoubleConsumer setter) {
        addRenderableWidget(new ConfigSlider(nextX(), nextY(), columnWidth(), label, min, max, step, current, setter));
        slot++;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 9, 0xFFFFFFFF);
        for (int i = 0; i < swatches.size(); i++) {
            Button b = swatches.get(i);
            graphics.fill(b.getX() + 4, b.getY() + 6, b.getX() + 12, b.getY() + 14,
                    0xFF000000 | FreecamClient.config().colors[i]);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        FreecamClient.saveConfig();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
        // Para a fala anterior, para não tocar duas ao mesmo tempo.
        minecraft.getSoundManager().stop(VOICE);
        minecraft.getSoundManager().play(VOICE);
    }
}
