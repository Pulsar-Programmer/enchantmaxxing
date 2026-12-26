package net.nosam08.enchantmaxxing.trims;

import org.jetbrains.annotations.Nullable;

/** The choice under the mouse, shown on the armor stand before it is picked. */
final class Pointed {

    @Nullable private String value;

    void enter(String value) {
        this.value = value;
    }

    /** The next choice may have been entered before this one is left, so only this one is dropped. */
    void leave(String value) {
        if (value.equals(this.value)) this.value = null;
    }

    void clear() {
        this.value = null;
    }

    /** The choice under the mouse, or else the picked one. */
    @Nullable
    String or(@Nullable String picked) {
        return this.value != null ? this.value : picked;
    }
}
