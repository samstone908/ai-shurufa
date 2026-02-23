/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2025 AI Shurufa Contributors
 */
package org.fcitx.fcitx5.android.input.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.core.FcitxKeyMapping
import org.fcitx.fcitx5.android.core.KeySym
import org.fcitx.fcitx5.android.data.theme.Theme
import org.fcitx.fcitx5.android.input.picker.PickerWindow
import org.fcitx.fcitx5.android.input.popup.PopupAction
import splitties.views.imageResource

/**
 * 九宫格 T9 键盘。
 *
 * 布局：
 *   [1 ,.!?]  [2 abc]  [3 def]
 *   [4 ghi]   [5 jkl]  [6 mno]
 *   [7 pqrs]  [8 tuv]  [9 wxyz]
 *   [ABC] [!?#] [0 空格] [退格] [回车]
 *
 * 输入逻辑：
 * 维护数字缓冲区。用户按 2-9 时追加数字，通过 T9PinyinTable 做最优分词，
 * 将分词结果（用撇号分隔的拼音字母）发送给 fcitx 引擎，由引擎完成候选词匹配。
 * 每次缓冲区变化时，先退格清除之前发送的内容，再重新发送新的分词结果。
 */
@SuppressLint("ViewConstructor")
class T9Keyboard(
    context: Context,
    theme: Theme,
) : BaseKeyboard(context, theme, Layout) {

    companion object {
        const val Name = "T9"

        /** T9 数字键 2-9 发送的 action 标记前缀 */
        const val T9_DIGIT_PREFIX = "t9digit:"

        /** 数字缓冲区最大长度，防止超长输入导致 DP 卡顿 */
        private const val MAX_DIGIT_LENGTH = 24

        /** 节流延迟（毫秒），连续按键时合并重发请求 */
        private const val THROTTLE_DELAY_MS = 80L

        val Layout: List<List<KeyDef>> = listOf(
            listOf(
                T9Key("1", ",.!?", 0xffb1),
                T9Key("2", "abc", 0xffb2),
                T9Key("3", "def", 0xffb3),
            ),
            listOf(
                T9Key("4", "ghi", 0xffb4),
                T9Key("5", "jkl", 0xffb5),
                T9Key("6", "mno", 0xffb6),
            ),
            listOf(
                T9Key("7", "pqrs", 0xffb7),
                T9Key("8", "tuv", 0xffb8),
                T9Key("9", "wxyz", 0xffb9),
            ),
            listOf(
                LayoutSwitchKey("ABC", TextKeyboard.Name, 0.2f),
                LayoutSwitchKey("!?#", PickerWindow.Key.Symbol.name, 0.13333f, KeyDef.Appearance.Variant.AltForeground),
                T9Key("0", " ", 0xffb0, percentWidth = 0.26667f),
                BackspaceKey(0.2f),
                ReturnKey(0.2f),
            )
        )
    }

    /** 数字缓冲区 */
    private val digitBuffer = StringBuilder()

    /** 当前已发送给引擎的字符数（包括撇号分隔符） */
    private var sentCharCount = 0

    /** 上次发送给引擎的拼音串，用于避免重复发送导致闪烁 */
    private var lastSentPinyin = ""

    /** 节流用 Handler，合并连续按键的重发请求 */
    private val handler = Handler(Looper.getMainLooper())
    private val resendRunnable = Runnable { resendPinyin() }

    /**
     * 请求重发拼音（带节流）。连续快速按键时只在最后一次按键后执行重发。
     * 退格操作不节流，立即执行以保证响应性。
     */
    private fun requestResend(immediate: Boolean = false) {
        handler.removeCallbacks(resendRunnable)
        if (immediate) {
            resendPinyin()
        } else {
            handler.postDelayed(resendRunnable, THROTTLE_DELAY_MS)
        }
    }

    val backspace: ImageKeyView by lazy { findViewById(R.id.button_backspace) }
    val `return`: ImageKeyView by lazy { findViewById(R.id.button_return) }

    override fun onReturnDrawableUpdate(returnDrawable: Int) {
        `return`.img.imageResource = returnDrawable
    }

    @SuppressLint("MissingSuperCall")
    override fun onPopupAction(action: PopupAction) {
        // T9 键盘不需要弹出预览
    }

    override fun onAction(action: KeyAction, source: KeyActionListener.Source) {
        when {
            // 拦截 T9 数字键 2-9
            action is KeyAction.FcitxKeyAction && action.act.startsWith(T9_DIGIT_PREFIX) -> {
                val digit = action.act.removePrefix(T9_DIGIT_PREFIX)[0]
                digitBuffer.append(digit)
                requestResend()
            }
            // 拦截退格键：缓冲区有内容时从缓冲区删除
            action is KeyAction.SymAction
                && action.sym == KeySym(FcitxKeyMapping.FcitxKey_BackSpace) -> {
                if (digitBuffer.isNotEmpty()) {
                    digitBuffer.deleteCharAt(digitBuffer.length - 1)
                    requestResend(immediate = true)
                } else {
                    super.onAction(action, source)
                }
            }
            // 回车：清空缓冲区，正常处理
            action is KeyAction.SymAction
                && action.sym == KeySym(FcitxKeyMapping.FcitxKey_Return) -> {
                resetBuffer()
                super.onAction(action, source)
            }
            // 0 键（空格）和 1 键（标点）：清空缓冲区后正常发送
            action is KeyAction.FcitxKeyAction
                && (action.act == " " || action.act == ",") -> {
                resetBuffer()
                super.onAction(action, source)
            }
            // 布局切换等其他 action 正常传递
            else -> super.onAction(action, source)
        }
    }

    /**
     * 清除引擎中已输入的字符，根据当前缓冲区重新发送最优拼音分词结果。
     * 优化：只在拼音串真正变化时才退格重发，减少闪烁。
     */
    private fun resendPinyin() {
        if (digitBuffer.isEmpty()) {
            // 清空：退格清除之前的内容
            val backspaceAction = KeyAction.SymAction(KeySym(FcitxKeyMapping.FcitxKey_BackSpace))
            repeat(sentCharCount) {
                super.onAction(backspaceAction, KeyActionListener.Source.Keyboard)
            }
            sentCharCount = 0
            lastSentPinyin = ""
            return
        }

        // 对数字序列做最优拼音分词
        val digits = digitBuffer.toString()
        val syllables = segmentPinyin(digits)
        val pinyinStr = syllables.joinToString("'")

        // 如果拼音串没变化，跳过重发（减少闪烁）
        if (pinyinStr == lastSentPinyin) return

        // 退格清除之前发送的所有字符
        val backspaceAction = KeyAction.SymAction(KeySym(FcitxKeyMapping.FcitxKey_BackSpace))
        repeat(sentCharCount) {
            super.onAction(backspaceAction, KeyActionListener.Source.Keyboard)
        }

        // 逐字符发送新的拼音串给引擎
        for (ch in pinyinStr) {
            super.onAction(
                KeyAction.FcitxKeyAction(ch.toString()),
                KeyActionListener.Source.Keyboard
            )
        }
        sentCharCount = pinyinStr.length
        lastSentPinyin = pinyinStr
    }

    /**
     * 对 T9 数字序列做最优拼音分词。
     *
     * 策略（按优先级）：
     * 1. 词级 override：完整数字串匹配高频词表时直接返回，跳过 DP
     * 2. 音节级 DP：fallback 数越少越好 > 音节数越少越好 > 累加频率越高越好
     *    - "音节数优先"防止碎片化（如 yi+e+yi+e 替代 xie+xie）
     *    - 每个位置遍历所有候选音节，不只取频率最高的
     * 3. 窗口上限：只处理末尾 MAX_DIGIT_LENGTH 位，避免长输入卡顿
     */
    private fun segmentPinyin(digits: String): List<String> {
        // 词级 override：高频词直接查表
        T9PinyinTable.wordOverride[digits]?.let { return it }

        // 窗口限制：超长输入只处理末尾部分
        val processDigits = if (digits.length > MAX_DIGIT_LENGTH) {
            digits.substring(digits.length - MAX_DIGIT_LENGTH)
        } else {
            digits
        }

        val n = processDigits.length
        if (n == 0) return emptyList()

        // dp[i] = 从位置 i 到末尾的最优解
        // 比较优先级：fallbackCount 少 > syllableCount 少 > totalFreq 高
        data class DpResult(
            val fallbackCount: Int,
            val syllableCount: Int,
            val totalFreq: Int,
            val syllables: List<String>
        )

        val cache = arrayOfNulls<DpResult>(n + 1)
        cache[n] = DpResult(0, 0, 0, emptyList())

        fun isBetter(a: DpResult, b: DpResult): Boolean {
            if (a.fallbackCount != b.fallbackCount) return a.fallbackCount < b.fallbackCount
            if (a.syllableCount != b.syllableCount) return a.syllableCount < b.syllableCount
            return a.totalFreq > b.totalFreq
        }

        fun dp(pos: Int): DpResult {
            if (pos >= n) return cache[n]!!
            cache[pos]?.let { return it }

            var best: DpResult? = null

            // 尝试从 pos 开始取长度 1..6 的子串
            for (len in 1..minOf(6, n - pos)) {
                val sub = processDigits.substring(pos, pos + len)
                val matches = T9PinyinTable.lookupExact(sub)
                if (matches.isNotEmpty()) {
                    val rest = dp(pos + len)
                    for (syllable in matches) {
                        val freq = T9PinyinTable.getFrequency(syllable)
                        val candidate = DpResult(
                            rest.fallbackCount,
                            1 + rest.syllableCount,
                            freq + rest.totalFreq,
                            listOf(syllable) + rest.syllables
                        )
                        if (best == null || isBetter(candidate, best!!)) {
                            best = candidate
                        }
                    }
                }
            }

            if (best != null) {
                cache[pos] = best
                return best!!
            }

            // Fallback：当前数字取对应的第一个字母
            val fallbackChar = T9PinyinTable.digitToLetters[processDigits[pos]]?.first()?.toString()
                ?: processDigits[pos].toString()
            val rest = dp(pos + 1)
            val result = DpResult(rest.fallbackCount + 1, 1 + rest.syllableCount, rest.totalFreq, listOf(fallbackChar) + rest.syllables)
            cache[pos] = result
            return result
        }

        return dp(0).syllables
    }

    private fun resetBuffer() {
        handler.removeCallbacks(resendRunnable)
        digitBuffer.clear()
        sentCharCount = 0
        lastSentPinyin = ""
    }

    override fun onDetach() {
        resetBuffer()
        super.onDetach()
    }
}

/**
 * T9 数字键定义。
 * 2-9 键发送带 T9_DIGIT_PREFIX 标记的 FcitxKeyAction，由 T9Keyboard.onAction 拦截。
 * 0 键发送空格，1 键发送逗号。
 */
class T9Key(
    val digit: String,
    val letters: String,
    val keySym: Int,
    percentWidth: Float = 0.33333f,
) : KeyDef(
    Appearance.AltText(
        displayText = digit,
        altText = letters,
        textSize = 26f,
        percentWidth = percentWidth,
        variant = Appearance.Variant.Normal
    ),
    behaviors = setOf(
        Behavior.Press(
            when (digit) {
                "0" -> KeyAction.FcitxKeyAction(" ")
                "1" -> KeyAction.FcitxKeyAction(",")
                else -> KeyAction.FcitxKeyAction("${T9Keyboard.T9_DIGIT_PREFIX}$digit")
            }
        )
    ),
    popup = arrayOf(
        Popup.Preview(digit),
        Popup.Keyboard(digit)
    )
)
