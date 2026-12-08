package blbl.cat3399.feature.player

import blbl.cat3399.core.prefs.AppPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerSettingsPersistencePolicyTest {
    @Test
    fun smartPersistence_persistsPreferences_butKeepsTemporaryOverridesSessionOnly() {
        assertTrue(PlayerSettingsPersistencePolicy.shouldPersist(PlayerSettingPersistCategory.PREFERENCE))
        assertFalse(PlayerSettingsPersistencePolicy.shouldPersist(PlayerSettingPersistCategory.TEMPORARY))
    }

    @Test
    fun smartPersistence_persistsNormalPlaybackModes_butKeepsLoopOneTemporary() {
        assertTrue(PlayerSettingsPersistencePolicy.shouldPersistPlaybackMode(AppPrefs.PLAYER_PLAYBACK_MODE_PARTS_LIST))
        assertTrue(PlayerSettingsPersistencePolicy.shouldPersistPlaybackMode(AppPrefs.PLAYER_PLAYBACK_MODE_RECOMMEND))
        assertFalse(PlayerSettingsPersistencePolicy.shouldPersistPlaybackMode(AppPrefs.PLAYER_PLAYBACK_MODE_LOOP_ONE))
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
