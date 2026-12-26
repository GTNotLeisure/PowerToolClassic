package com.powertoolclassic.panel;

import net.minecraft.nbt.NBTTagCompound;

/**
 * Display settings that can be copied and pulled back inside their allowed range, so the shared display code can
 * check what a player sent without knowing the kind of display.
 */
public interface SettingsCopy<S> {

    /** Returns an independent copy; render caches compare settings by reference, so a change is always a copy. */
    S copy();

    /** Pulls every value back inside its allowed range. */
    void clamp();

    /** Writes every value under its own key. */
    void write(NBTTagCompound tag);

    /** Reads what {@link #write} wrote. */
    void read(NBTTagCompound tag);
}
