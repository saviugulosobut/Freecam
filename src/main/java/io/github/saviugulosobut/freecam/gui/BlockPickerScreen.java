package io.github.saviugulosobut.freecam.gui;

import io.github.saviugulosobut.freecam.FreecamClient;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Busca e marca os blocos que o ESP e o radar devem destacar. */
public final class BlockPickerScreen extends Screen {
    private final Screen parent;
    private final List<Button> buttons = new ArrayList<>();
    private final List<Block> matches = new ArrayList<>();
    private String query = "";
    private int page;
    private Button previous;
    private Button next;

    public BlockPickerScreen(Screen parent) {
        super(Component.literal("Escolher blocos"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        buttons.clear();
        int columnWidth = Math.min(154, (width - 16) / 2);
        EditBox search = new EditBox(font, width / 2 - 100, 22, 200, 18, Component.literal("Buscar"));
        search.setValue(query);
        search.setResponder(text -> {
            query = text;
            page = 0;
            filter();
        });
        addRenderableWidget(search);
        setInitialFocus(search);

        int rows = Math.max(1, (height - 76) / 22);
        for (int i = 0; i < rows * 2; i++) {
            int index = i;
            int x = i % 2 == 0 ? width / 2 - columnWidth - 2 : width / 2 + 2;
            buttons.add(addRenderableWidget(Button.builder(Component.empty(), b -> select(index))
                    .bounds(x, 46 + i / 2 * 22, columnWidth, 20).build()));
        }
        previous = addRenderableWidget(Button.builder(Component.literal("<"), b -> turn(-1))
                .bounds(width / 2 - 122, height - 26, 30, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Limpar"), b -> {
            FreecamClient.config().customBlocks.clear();
            filter();
        }).bounds(width / 2 - 88, height - 26, 86, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Concluir"), b -> onClose())
                .bounds(width / 2 + 2, height - 26, 86, 20).build());
        next = addRenderableWidget(Button.builder(Component.literal(">"), b -> turn(1))
                .bounds(width / 2 + 92, height - 26, 30, 20).build());
        filter();
    }

    private static String id(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }

    private void filter() {
        String text = query.toLowerCase(Locale.ROOT).trim();
        matches.clear();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!block.defaultBlockState().isAir() && (text.isEmpty() || id(block).contains(text)
                    || block.getName().getString().toLowerCase(Locale.ROOT).contains(text))) {
                matches.add(block);
            }
        }
        // Os já escolhidos aparecem primeiro.
        matches.sort(Comparator.comparing(block -> !FreecamClient.config().customBlocks.contains(id(block))));
        refresh();
    }

    private void select(int index) {
        int position = page * buttons.size() + index;
        if (position >= matches.size()) {
            return;
        }
        List<String> chosen = FreecamClient.config().customBlocks;
        String key = id(matches.get(position));
        if (!chosen.remove(key)) {
            chosen.add(key);
        }
        refresh();
    }

    private void turn(int delta) {
        page += delta;
        refresh();
    }

    private void refresh() {
        int size = buttons.size();
        page = Math.max(0, Math.min(page, (matches.size() - 1) / size));
        for (int i = 0; i < size; i++) {
            Button button = buttons.get(i);
            int position = page * size + i;
            button.visible = position < matches.size();
            if (button.visible) {
                Block block = matches.get(position);
                boolean chosen = FreecamClient.config().customBlocks.contains(id(block));
                button.setMessage(Component.literal((chosen ? "§a✔ " : "") + block.getName().getString()));
            }
        }
        previous.active = page > 0;
        next.active = (page + 1) * size < matches.size();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font,
                "Blocos escolhidos: " + FreecamClient.config().customBlocks.size(), width / 2, 9, 0xFFFFFFFF);
        for (int i = 0; i < buttons.size(); i++) {
            Button button = buttons.get(i);
            int position = page * buttons.size() + i;
            if (button.visible && position < matches.size()) {
                graphics.renderItem(new ItemStack(matches.get(position)), button.getX() + 2, button.getY() + 2);
            }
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
    }
}
