package com.zombicity.entity;

/** Zombis que lanzan hechizos (levantan los brazos y se les dibujan orbes en las manos mientras conjuran). */
public interface Caster {
    boolean isCasting();

    /** Color del hechizo (0xRRGGBB) para los efectos. */
    int spellColor();
}
