package io.github.saviugulosobut.freecam.container;

public enum ContainerType {
    CHEST("Baú"),
    DOUBLE_CHEST("Baú grande"),
    TRAPPED_CHEST("Baú com armadilha"),
    ENDER_CHEST("Baú do End"),
    SHULKER("Shulker Box"),
    BARREL("Barril"),
    OTHER("Outros"),
    BLOCK("Bloco");

    private final String label;

    ContainerType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
