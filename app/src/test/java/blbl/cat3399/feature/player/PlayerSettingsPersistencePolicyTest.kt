package blbl.cat3399.feature.player

import blbl.cat3399.core.prefs.AppPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerSettingsPersistencePolicyTest {
    @Test
    fun smartMode_persistsPreferences_butKeepsTemporaryOverridesSessionOnly() {
        assertTrue(
            PlayerSettingsPersistencePolicy.shouldPersist(
                persistMode = AppPrefs.PLAYER_SETTINGS_PERSIST_SMART,
                category = PlayerSettingPersistCategory.PREFERENCE,
            ),
        )
        assertFalse(
            PlayerSettingsPersistencePolicy.shouldPersist(
                persistMode = AppPrefs.PLAYER_SETTINGS_PERSIST_SMART,
                category = PlayerSettingPersistCategory.TEMPORARY,
            ),
        )
        assertTrue(
            PlayerSettingsPersistencePolicy.shouldResetTemporaryOverridesOnUnrelatedMedia(
                AppPrefs.PLAYER_SETTINGS_PERSIST_SMART,
            ),
        )
    }

    @Test
    fun smartMode_persistsNormalPlaybackModes_butKeepsLoopOneTemporary() {
        assertTrue(
            PlayerSettingsPersistencePolicy.shouldPersistPlaybackMode(
                persistMode = AppPrefs.PLAYER_SETTINGS_PERSIST_SMART,
                pickedModeCode = AppPrefs.PLAYER_PLAYBACK_MODE_PARTS_LIST,
            ),
        )
        assertTrue(
            PlayerSettingsPersistencePolicy.shouldPersistPlaybackMode(
                persistMode = AppPrefs.PLAYER_SETTINGS_PERSIST_SMART,
                pickedModeCode = AppPrefs.PLAYER_PLAYBACK_MODE_RECOMMEND,
            ),
        )
        assertFalse(
            PlayerSettingsPersistencePolicy.shouldPersistPlaybackMode(
                persistMode = AppPrefs.PLAYER_SETTINGS_PERSIST_SMART,
                pickedModeCode = AppPrefs.PLAYER_PLAYBACK_MODE_LOOP_ONE,
            ),
        )
    }

    @Test
    fun sessionOnlyMode_neverPersistsAnySetting() {
        assertFalse(
            PlayerSettingsPersistencePolicy.shouldPersist(
                persistMode = AppPrefs.PLAYER_SETTINGS_PERSIST_SESSION_ONLY,
                category = PlayerSettingPersistCategory.PREFERENCE,
            ),
        )
        assertFalse(
            PlayerSettingsPersistencePolicy.shouldPersist(
                persistMode = AppPrefs.PLAYER_SETTINGS_PERSIST_SESSION_ONLY,
                category = PlayerSettingPersistCategory.TEMPORARY,
            ),
        )
        assertFalse(
            PlayerSettingsPersistencePolicy.shouldPersistPlaybackMode(
                persistMode = AppPrefs.PLAYER_SETTINGS_PERSIST_SESSION_ONLY,
                pickedModeCode = AppPrefs.PLAYER_PLAYBACK_MODE_PARTS_LIST,
            ),
        )
    }

    @Test
    fun allMode_persistsBothPreferencesAndTemporaryOverrides() {
        assertTrue(
            PlayerSettingsPersistencePolicy.shouldPersist(
                persistMode = AppPrefs.PLAYER_SETTINGS_PERSIST_ALL,
                category = PlayerSettingPersistCategory.PREFERENCE,
            ),
        )
        assertTrue(
            PlayerSettingsPersistencePolicy.shouldPersist(
                persistMode = AppPrefs.PLAYER_SETTINGS_PERSIST_ALL,
                category = PlayerSettingPersistCategory.TEMPORARY,
            ),
        )
        assertTrue(
            PlayerSettingsPersistencePolicy.shouldPersistPlaybackMode(
                persistMode = AppPrefs.PLAYER_SETTINGS_PERSIST_ALL,
                pickedModeCode = AppPrefs.PLAYER_PLAYBACK_MODE_LOOP_ONE,
            ),
        )
        assertFalse(
            PlayerSettingsPersistencePolicy.shouldResetTemporaryOverridesOnUnrelatedMedia(
                AppPrefs.PLAYER_SETTINGS_PERSIST_ALL,
            ),
        )
    }

    @Test
    fun playbackSpeeds_matchConfiguredTiers_andFormatCleanly() {
        assertEquals(listOf(1.0f, 1.5f, 2.0f, 2.5f, 3.0f), PlaybackSettingChoices.playbackSpeeds)
        assertEquals("1.0x", PlaybackSettingChoices.formatPlaybackSpeed(1.0f))
        assertEquals("1.5x", PlaybackSettingChoices.formatPlaybackSpeed(1.5f))
        assertEquals("2.0x", PlaybackSettingChoices.formatPlaybackSpeed(2.0f))
        assertEquals("2.5x", PlaybackSettingChoices.formatPlaybackSpeed(2.5f))
        assertEquals("3.0x", PlaybackSettingChoices.formatPlaybackSpeed(3.0f))
        assertEquals("1.25x", PlaybackSettingChoices.formatPlaybackSpeed(1.25f))
    }

    @Test
    fun normalizePlayerSettingsPersistMode_defaultsToSmart() {
        assertEquals(AppPrefs.PLAYER_SETTINGS_PERSIST_SMART, AppPrefs.normalizePlayerSettingsPersistMode(null))
        assertEquals(AppPrefs.PLAYER_SETTINGS_PERSIST_SMART, AppPrefs.normalizePlayerSettingsPersistMode("unknown"))
        assertEquals(
            AppPrefs.PLAYER_SETTINGS_PERSIST_SESSION_ONLY,
            AppPrefs.normalizePlayerSettingsPersistMode("session_only"),
        )
        assertEquals(AppPrefs.PLAYER_SETTINGS_PERSIST_ALL, AppPrefs.normalizePlayerSettingsPersistMode("all"))
    }

    @Test
    fun qnShortLabel_formatsCommonQualitiesConcisely() {
        assertEquals("4K", qnShortLabel(120))
        assertEquals("1080P60", qnShortLabel(116))
        assertEquals("1080P+", qnShortLabel(112))
        assertEquals("1080P", qnShortLabel(80))
        assertEquals("720P", qnShortLabel(64))
        assertEquals("HDR", qnShortLabel(125))
        assertEquals("杜比视界", qnShortLabel(126))
        assertEquals("画质", qnShortLabel(0))
    }
}
