package blbl.cat3399.feature.player

import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import blbl.cat3399.R
import blbl.cat3399.core.net.BiliClient
import blbl.cat3399.core.ui.UiScale
import blbl.cat3399.core.ui.uiScaler
import kotlin.math.abs

private const val SPEED_EPSILON = 0.01f

internal enum class PlayerQuickStripMode {
    NONE,
    SPEED,
    QUALITY,
}

internal fun PlayerActivity.isSpeedQuickStripVisible(): Boolean =
    binding.speedQuickStrip.visibility == View.VISIBLE

internal fun PlayerActivity.initSpeedQuickStrip() {
    updateSpeedButtonUi()
    updateQualityButtonUi()
}

internal fun PlayerActivity.toggleSpeedQuickStrip() {
    if (isSpeedQuickStripVisible() && quickStripMode == PlayerQuickStripMode.SPEED) {
        hideSpeedQuickStrip(restoreFocusToSpeedButton = true)
    } else {
        showSpeedQuickStrip()
    }
}

internal fun PlayerActivity.toggleQualityQuickStrip() {
    if (isSpeedQuickStripVisible() && quickStripMode == PlayerQuickStripMode.QUALITY) {
        hideSpeedQuickStrip(restoreFocusToSpeedButton = true)
    } else {
        showQualityQuickStrip()
    }
}

internal fun PlayerActivity.showSpeedQuickStrip() {
    if (isOverlayPanelVisible() || isTouchLocked()) return
    setControlsVisible(true)
    quickStripMode = PlayerQuickStripMode.SPEED
    populateSpeedQuickStripChips()
    binding.speedQuickStrip.visibility = View.VISIBLE
    alignQuickStripToAnchor(binding.btnSpeed)
    noteUserInteraction()

    val options = PlaybackSettingChoices.playbackSpeeds
    val currentSpeed = currentPlaybackSpeedOrDefault()
    val targetIdx = options.indices.minByOrNull { abs(options[it] - currentSpeed) } ?: 0
    val targetChip = binding.speedQuickStrip.getChildAt(targetIdx)
    suppressSpeedStripFocusApply = true
    binding.speedQuickStrip.post {
        alignQuickStripToAnchor(binding.btnSpeed)
        targetChip?.requestFocus()
        binding.speedQuickStrip.post {
            suppressSpeedStripFocusApply = false
        }
    }
}

internal fun PlayerActivity.showQualityQuickStrip() {
    if (isOverlayPanelVisible() || isTouchLocked()) return
    val qns = quickStripQualityOptions()
    if (qns.isEmpty()) {
        showResolutionDialog()
        return
    }
    setControlsVisible(true)
    quickStripMode = PlayerQuickStripMode.QUALITY
    populateQualityQuickStripChips(qns)
    binding.speedQuickStrip.visibility = View.VISIBLE
    alignQuickStripToAnchor(binding.btnQuality)
    noteUserInteraction()

    val currentQn = currentDisplayQualityQn()
    val targetIdx = qns.indexOfFirst { it == currentQn }.takeIf { it >= 0 } ?: 0
    val targetChip = binding.speedQuickStrip.getChildAt(targetIdx)
    binding.speedQuickStrip.post {
        alignQuickStripToAnchor(binding.btnQuality)
        targetChip?.requestFocus()
    }
}

internal fun PlayerActivity.hideSpeedQuickStrip(restoreFocusToSpeedButton: Boolean = true) {
    val previousMode = quickStripMode
    quickStripMode = PlayerQuickStripMode.NONE
    if (!isSpeedQuickStripVisible()) return
    suppressSpeedStripFocusApply = false
    binding.speedQuickStrip.visibility = View.GONE
    if (restoreFocusToSpeedButton && osdMode == PlayerActivity.OsdMode.Full) {
        val anchor =
            if (previousMode == PlayerQuickStripMode.QUALITY) binding.btnQuality else binding.btnSpeed
        anchor.post {
            if (anchor.visibility == View.VISIBLE && anchor.isFocusable) {
                anchor.requestFocus()
            } else {
                focusFirstControl()
            }
        }
    }
}

private fun PlayerActivity.currentPlaybackSpeedOrDefault(): Float {
    val raw = if (isSessionInitialized()) session.playbackSpeed else BiliClient.prefs.playerSpeed
    return raw.takeIf { it.isFinite() }?.coerceIn(0.25f, 4.0f) ?: 1.0f
}

private fun PlayerActivity.currentDisplayQualityQn(): Int {
    if (!isSessionInitialized()) return BiliClient.prefs.playerPreferredQn
    return selectedResolutionQn()
}

private fun PlayerActivity.quickStripQualityOptions(): List<Int> {
    val available = lastAvailableQns.filter { it > 0 }.distinct()
    val source =
        if (available.isNotEmpty()) {
            available
        } else {
            PlaybackSettingChoices.resolutionQns
        }
    // Show highest quality first on the left (e.g. 4K | 1080P60 | 1080P | 720P) for fast selection.
    return source.sortedByDescending { qnRank(it) }
}

internal fun PlayerActivity.updateSpeedButtonUi() {
    val speed = currentPlaybackSpeedOrDefault()
    binding.btnSpeed.text = PlaybackSettingChoices.formatPlaybackSpeed(speed)
    val isBoosted = abs(speed - 1.0f) >= SPEED_EPSILON
    val colorRes = if (isBoosted) R.color.blbl_blue else R.color.player_button_tint
    binding.btnSpeed.setTextColor(ContextCompat.getColor(this, colorRes))
}

internal fun PlayerActivity.updateQualityButtonUi() {
    val qn = currentDisplayQualityQn()
    binding.btnQuality.text = qnShortLabel(qn)
    binding.btnQuality.setTextColor(ContextCompat.getColor(this, R.color.player_button_tint))
    if (isSpeedQuickStripVisible() && quickStripMode == PlayerQuickStripMode.QUALITY) {
        updateQualityQuickStripSelectionUi()
    }
}

internal fun PlayerActivity.updateSpeedQuickStripSelectionUi() {
    if (quickStripMode != PlayerQuickStripMode.SPEED) return
    val strip = binding.speedQuickStrip
    val options = PlaybackSettingChoices.playbackSpeeds
    val currentSpeed = currentPlaybackSpeedOrDefault()
    val selectedIdx = options.indices.minByOrNull { abs(options[it] - currentSpeed) } ?: 0
    val activeColor = ContextCompat.getColor(this, R.color.blbl_blue)
    val normalColor = ContextCompat.getColor(this, R.color.player_button_tint)
    for (i in 0 until strip.childCount) {
        val chip = strip.getChildAt(i) as? TextView ?: continue
        val isSelected = i == selectedIdx && abs(options[i] - currentSpeed) < SPEED_EPSILON
        chip.isSelected = isSelected
        chip.setTextColor(if (isSelected) activeColor else normalColor)
    }
}

internal fun PlayerActivity.updateQualityQuickStripSelectionUi() {
    if (quickStripMode != PlayerQuickStripMode.QUALITY) return
    val strip = binding.speedQuickStrip
    val currentQn = currentDisplayQualityQn()
    val activeColor = ContextCompat.getColor(this, R.color.blbl_blue)
    val normalColor = ContextCompat.getColor(this, R.color.player_button_tint)
    for (i in 0 until strip.childCount) {
        val chip = strip.getChildAt(i) as? TextView ?: continue
        val qn = chip.tag as? Int ?: continue
        val isSelected = qn == currentQn
        chip.isSelected = isSelected
        chip.setTextColor(if (isSelected) activeColor else normalColor)
    }
}

internal fun PlayerActivity.rebuildSpeedQuickStripChips() {
    if (!isSpeedQuickStripVisible()) return
    when (quickStripMode) {
        PlayerQuickStripMode.SPEED -> {
            resizeExistingQuickStripChips()
            alignQuickStripToAnchor(binding.btnSpeed)
        }

        PlayerQuickStripMode.QUALITY -> {
            resizeExistingQuickStripChips()
            alignQuickStripToAnchor(binding.btnQuality)
        }

        PlayerQuickStripMode.NONE -> Unit
    }
}

private fun PlayerActivity.resizeExistingQuickStripChips() {
    val strip = binding.speedQuickStrip
    if (strip.childCount <= 0) return
    val uiScale = UiScale.factor(this).takeIf { it.isFinite() && it > 0f } ?: 1.0f
    val scaler = binding.root.context.uiScaler(uiScale)
    val chipHeight = scaler.scaledDimenPx(R.dimen.player_speed_strip_chip_height).coerceAtLeast(1)
    val chipMinWidth = scaler.scaledDimenPx(R.dimen.player_speed_strip_chip_min_width).coerceAtLeast(1)
    val chipPadH = scaler.scaledDimenPx(R.dimen.player_speed_strip_chip_padding_h)
    val chipGap = scaler.scaledDimenPx(R.dimen.player_speed_strip_chip_gap)
    val chipTextSizePx = scaler.scaledDimenPxF(R.dimen.player_speed_strip_chip_text_size)

    for (index in 0 until strip.childCount) {
        val chip = strip.getChildAt(index) as? TextView ?: continue
        chip.minWidth = chipMinWidth
        if (chip.paddingLeft != chipPadH || chip.paddingRight != chipPadH) {
            chip.setPadding(chipPadH, 0, chipPadH, 0)
        }
        chip.setTextSize(TypedValue.COMPLEX_UNIT_PX, chipTextSizePx)
        (chip.layoutParams as? LinearLayout.LayoutParams)?.let { lp ->
            val expectedMargin = if (index > 0) chipGap else 0
            if (lp.height != chipHeight || lp.marginStart != expectedMargin) {
                lp.height = chipHeight
                lp.marginStart = expectedMargin
                chip.layoutParams = lp
            }
        }
    }
}

private fun PlayerActivity.createQuickStripChip(
    label: String,
    index: Int,
    totalCount: Int,
    chipHeight: Int,
    chipMinWidth: Int,
    chipPadH: Int,
    chipGap: Int,
    chipTextSizePx: Float,
): TextView {
    return TextView(this).apply {
        id = View.generateViewId()
        text = label
        gravity = Gravity.CENTER
        includeFontPadding = false
        minWidth = chipMinWidth
        setPadding(chipPadH, 0, chipPadH, 0)
        setTextSize(TypedValue.COMPLEX_UNIT_PX, chipTextSizePx)
        setTypeface(typeface, android.graphics.Typeface.BOLD)
        setBackgroundResource(R.drawable.bg_player_speed_chip)
        isClickable = true
        isFocusable = true
        isFocusableInTouchMode = false
        layoutParams =
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                chipHeight,
            ).apply {
                if (index > 0) marginStart = chipGap
            }
        setOnKeyListener { _, keyCode, event ->
            if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
            noteUserInteraction()
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    hideSpeedQuickStrip(restoreFocusToSpeedButton = true)
                    true
                }

                KeyEvent.KEYCODE_DPAD_UP -> true

                KeyEvent.KEYCODE_DPAD_LEFT -> index == 0

                KeyEvent.KEYCODE_DPAD_RIGHT -> index == totalCount - 1

                else -> false
            }
        }
    }
}

private fun PlayerActivity.wireHorizontalChipFocus(chips: List<TextView>) {
    chips.forEachIndexed { index, chip ->
        chip.nextFocusLeftId = chips[(index - 1).coerceAtLeast(0)].id
        chip.nextFocusRightId = chips[(index + 1).coerceAtMost(chips.lastIndex)].id
        chip.nextFocusUpId = chip.id
    }
}

private fun PlayerActivity.populateSpeedQuickStripChips() {
    val strip = binding.speedQuickStrip
    strip.removeAllViews()
    val uiScale = UiScale.factor(this).takeIf { it.isFinite() && it > 0f } ?: 1.0f
    val scaler = binding.root.context.uiScaler(uiScale)
    val chipHeight = scaler.scaledDimenPx(R.dimen.player_speed_strip_chip_height).coerceAtLeast(1)
    val chipMinWidth = scaler.scaledDimenPx(R.dimen.player_speed_strip_chip_min_width).coerceAtLeast(1)
    val chipPadH = scaler.scaledDimenPx(R.dimen.player_speed_strip_chip_padding_h)
    val chipGap = scaler.scaledDimenPx(R.dimen.player_speed_strip_chip_gap)
    val chipTextSizePx = scaler.scaledDimenPxF(R.dimen.player_speed_strip_chip_text_size)

    val options = PlaybackSettingChoices.playbackSpeeds
    val chips = ArrayList<TextView>(options.size)
    options.forEachIndexed { index, speed ->
        val chip =
            createQuickStripChip(
                label = PlaybackSettingChoices.formatPlaybackSpeed(speed),
                index = index,
                totalCount = options.size,
                chipHeight = chipHeight,
                chipMinWidth = chipMinWidth,
                chipPadH = chipPadH,
                chipGap = chipGap,
                chipTextSizePx = chipTextSizePx,
            )
        chip.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus || !isSpeedQuickStripVisible() || quickStripMode != PlayerQuickStripMode.SPEED) {
                return@setOnFocusChangeListener
            }
            noteUserInteraction()
            if (!suppressSpeedStripFocusApply && abs(currentPlaybackSpeedOrDefault() - speed) >= SPEED_EPSILON) {
                applyPlaybackSpeedSetting(speed, showHint = false)
            }
        }
        chip.setOnClickListener {
            noteUserInteraction()
            if (abs(currentPlaybackSpeedOrDefault() - speed) >= SPEED_EPSILON) {
                applyPlaybackSpeedSetting(speed, showHint = false)
            }
            hideSpeedQuickStrip(restoreFocusToSpeedButton = true)
        }
        chips.add(chip)
        strip.addView(chip)
    }
    wireHorizontalChipFocus(chips)
    updateSpeedQuickStripSelectionUi()
}

private fun PlayerActivity.populateQualityQuickStripChips(qns: List<Int>) {
    val strip = binding.speedQuickStrip
    strip.removeAllViews()
    val uiScale = UiScale.factor(this).takeIf { it.isFinite() && it > 0f } ?: 1.0f
    val scaler = binding.root.context.uiScaler(uiScale)
    val chipHeight = scaler.scaledDimenPx(R.dimen.player_speed_strip_chip_height).coerceAtLeast(1)
    val chipMinWidth = scaler.scaledDimenPx(R.dimen.player_speed_strip_chip_min_width).coerceAtLeast(1)
    val chipPadH = scaler.scaledDimenPx(R.dimen.player_speed_strip_chip_padding_h)
    val chipGap = scaler.scaledDimenPx(R.dimen.player_speed_strip_chip_gap)
    val chipTextSizePx = scaler.scaledDimenPxF(R.dimen.player_speed_strip_chip_text_size)

    val chips = ArrayList<TextView>(qns.size)
    qns.forEachIndexed { index, qn ->
        val chip =
            createQuickStripChip(
                label = qnShortLabel(qn),
                index = index,
                totalCount = qns.size,
                chipHeight = chipHeight,
                chipMinWidth = chipMinWidth,
                chipPadH = chipPadH,
                chipGap = chipGap,
                chipTextSizePx = chipTextSizePx,
            ).apply {
                tag = qn
            }
        chip.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus && isSpeedQuickStripVisible()) {
                noteUserInteraction()
            }
        }
        chip.setOnClickListener {
            noteUserInteraction()
            if (qn != currentDisplayQualityQn()) {
                applyResolutionSetting(qn)
            }
            hideSpeedQuickStrip(restoreFocusToSpeedButton = true)
        }
        chips.add(chip)
        strip.addView(chip)
    }
    wireHorizontalChipFocus(chips)
    updateQualityQuickStripSelectionUi()
}

private fun PlayerActivity.alignQuickStripToAnchor(anchor: View) {
    val strip = binding.speedQuickStrip
    val parent = strip.parent as? View ?: return
    if (strip.width <= 0 || parent.width <= 0 || anchor.visibility != View.VISIBLE) return
    val anchorLoc = IntArray(2)
    val parentLoc = IntArray(2)
    anchor.getLocationInWindow(anchorLoc)
    parent.getLocationInWindow(parentLoc)
    val anchorCenterX = (anchorLoc[0] - parentLoc[0]) + anchor.width / 2f
    val desiredLeft = anchorCenterX - strip.width / 2f
    val minLeft = resources.getDimensionPixelSize(R.dimen.player_speed_strip_margin_start).toFloat()
    val maxLeft = (parent.width - strip.width - minLeft).coerceAtLeast(minLeft)
    val clampedLeft = desiredLeft.coerceIn(minLeft, maxLeft)
    val baseLeft = strip.left.toFloat()
    strip.translationX = clampedLeft - baseLeft
}
