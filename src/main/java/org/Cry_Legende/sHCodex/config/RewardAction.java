package org.Cry_Legende.sHCodex.config;

import java.util.Locale;

/**
 * Une récompense d'une première découverte.
 *
 * @param volume volume et {@code pitch}, pour SOUND
 * @param fadeIn {@code stay} et {@code fadeOut} compris, en ticks, pour TITLE et SUBTITLE
 */
public record RewardAction(ActionType type, String value, float volume, float pitch, int fadeIn, int stay, int fadeOut) {

    public enum ActionType {
        MESSAGE, COMMAND, SOUND, TITLE, SUBTITLE;

        /** Insensible à la casse ; null pour un nom inconnu ou absent. */
        static ActionType of(String name) {
            for (ActionType type : values()) {
                if (type.name().equals(name == null ? null : name.trim().toUpperCase(Locale.ROOT))) {
                    return type;
                }
            }
            return null;
        }
    }
}
