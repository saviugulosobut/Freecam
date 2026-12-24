package io.github.saviugulosobut.freecam.gui;

import io.github.saviugulosobut.freecam.skin.SkinChanger;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Lista os PNGs da pasta de skins, com páginas. */
public final class SkinScreen extends Screen {
    private final Screen parent;
    private int page;
    private String status = "Coloque PNGs 64x64 na pasta skins da instância";

    public SkinScreen(Screen parent) {
        super(Component.literal("Skins"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        List<String> skins = SkinChanger.list();
        int perPage = Math.max(1, (height - 110) / 22);
        int pages = Math.max(1, (skins.size() + perPage - 1) / perPage);
        page = Math.floorMod(page, pages);
        int y = 40;
        for (int i = page * perPage; i < Math.min(skins.size(), (page + 1) * perPage); i++) {
            String name = skins.get(i);
            addRenderableWidget(Button.builder(Component.literal(name.substring(0, name.length() - 4)), b ->
                    status = SkinChanger.choose(name) ? "Skin aplicada: " + name : "Não deu: precisa ser PNG 64x64")
                    .bounds(width / 2 - 100, y, 200, 20).build());
            y += 22;
        }
        int bottom = height - 50;
        addRenderableWidget(Button.builder(Component.literal("Skin original"), b -> {
            SkinChanger.reset();
            status = "Voltou para a skin original";
        }).bounds(width / 2 - 154, bottom, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Abrir pasta"),
                b -> Util.getPlatform().openFile(SkinChanger.folder().toFile()))
                .bounds(width / 2 - 50, bottom, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Próxima página"), b -> {
            page++;
            rebuildWidgets();
        }).bounds(width / 2 + 54, bottom, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Concluir"), b -> onClose())
                .bounds(width / 2 - 75, height - 26, 150, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 9, 0xFFFFFFFF);
        graphics.drawCenteredString(font, status, width / 2, 24, 0xFFAAAAAA);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
