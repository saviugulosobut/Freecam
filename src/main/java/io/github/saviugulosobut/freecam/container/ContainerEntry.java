package io.github.saviugulosobut.freecam.container;

import net.minecraft.world.phys.AABB;

/** visible: há linha de visão (calculado apenas com "através de paredes" desligado). */
public record ContainerEntry(ContainerType type, String name, AABB box, boolean visible) {
}
