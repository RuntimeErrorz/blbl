package blbl.cat3399.feature.player

import blbl.cat3399.core.prefs.AppPrefs
import blbl.cat3399.core.prefs.PlayerPlaybackModes

internal enum class PlayerSettingPersistCategory {
    /** Long-term user viewing preferences (resolution, codec, danmaku/subtitle styling, etc.). */
    PREFERENCE,

    /** Content-specific transient overrides (playback speed, debug overlay, subtitle lang). */
    TEMPORARY,
}

internal object PlayerSettingsPersistencePolicy {
    fun shouldPersist(
        persistMode: String,
        category: PlayerSettingPersistCategory,
    ): Boolean {
        return when (AppPrefs.normalizePlayerSettingsPersistMode(persistMode)) {
            AppPrefs.PLAYER_SETTINGS_PERSIST_ALL -> true
            AppPrefs.PLAYER_SETTINGS_PERSIST_SESSION_ONLY -> false
            else -> category == PlayerSettingPersistCategory.PREFERENCE
        }
    }

    fun shouldPersistPlaybackMode(
        persistMode: String,
        pickedModeCode: String,
    ): Boolean {
        val normalizedMode = PlayerPlaybackModes.normalize(pickedModeCode)
        val category =
            if (normalizedMode == AppPrefs.PLAYER_PLAYBACK_MODE_LOOP_ONE) {
                PlayerSettingPersistCategory.TEMPORARY
            } else {
                PlayerSettingPersistCategory.PREFERENCE
            }
        return shouldPersist(persistMode = persistMode, category = category)
    }

    fun shouldResetTemporaryOverridesOnUnrelatedMedia(persistMode: String): Boolean {
        return !shouldPersist(persistMode = persistMode, category = PlayerSettingPersistCategory.TEMPORARY)
    }
}
