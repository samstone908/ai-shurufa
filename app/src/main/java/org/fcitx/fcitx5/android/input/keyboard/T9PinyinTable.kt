/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2025 AI Shurufa Contributors
 */
package org.fcitx.fcitx5.android.input.keyboard

/**
 * T9 数字键到字母的映射，以及 T9 数字序列到合法拼音的查表。
 *
 * T9 键盘布局：
 * 2=abc, 3=def, 4=ghi, 5=jkl, 6=mno, 7=pqrs, 8=tuv, 9=wxyz
 */
object T9PinyinTable {

    /** 数字键 -> 对应字母 */
    val digitToLetters = mapOf(
        '2' to "abc",
        '3' to "def",
        '4' to "ghi",
        '5' to "jkl",
        '6' to "mno",
        '7' to "pqrs",
        '8' to "tuv",
        '9' to "wxyz"
    )

    /**
     * 所有合法拼音音节（不含声调），覆盖常用拼音。
     */
    private val allPinyinSyllables = listOf(
        "a", "ai", "an", "ang", "ao",
        "ba", "bai", "ban", "bang", "bao", "bei", "ben", "beng", "bi", "bian", "biao", "bie", "bin", "bing", "bo", "bu",
        "ca", "cai", "can", "cang", "cao", "ce", "cen", "ceng", "ci", "cong", "cou", "cu", "cuan", "cui", "cun", "cuo",
        "cha", "chai", "chan", "chang", "chao", "che", "chen", "cheng", "chi", "chong", "chou", "chu", "chua", "chuai", "chuan", "chuang", "chui", "chun", "chuo",
        "da", "dai", "dan", "dang", "dao", "de", "dei", "den", "deng", "di", "dia", "dian", "diao", "die", "ding", "diu", "dong", "dou", "du", "duan", "dui", "dun", "duo",
        "e", "ei", "en", "eng", "er",
        "fa", "fan", "fang", "fei", "fen", "feng", "fo", "fou", "fu",
        "ga", "gai", "gan", "gang", "gao", "ge", "gei", "gen", "geng", "gong", "gou", "gu", "gua", "guai", "guan", "guang", "gui", "gun", "guo",
        "ha", "hai", "han", "hang", "hao", "he", "hei", "hen", "heng", "hong", "hou", "hu", "hua", "huai", "huan", "huang", "hui", "hun", "huo",
        "ji", "jia", "jian", "jiang", "jiao", "jie", "jin", "jing", "jiong", "jiu", "ju", "juan", "jue", "jun",
        "ka", "kai", "kan", "kang", "kao", "ke", "kei", "ken", "keng", "kong", "kou", "ku", "kua", "kuai", "kuan", "kuang", "kui", "kun", "kuo",
        "la", "lai", "lan", "lang", "lao", "le", "lei", "leng", "li", "lia", "lian", "liang", "liao", "lie", "lin", "ling", "liu", "lo", "long", "lou", "lu", "luan", "lun", "luo", "lv", "lve",
        "ma", "mai", "man", "mang", "mao", "me", "mei", "men", "meng", "mi", "mian", "miao", "mie", "min", "ming", "miu", "mo", "mou", "mu",
        "na", "nai", "nan", "nang", "nao", "ne", "nei", "nen", "neng", "ni", "nian", "niang", "niao", "nie", "nin", "ning", "niu", "nong", "nou", "nu", "nuan", "nun", "nuo", "nv", "nve",
        "o", "ou",
        "pa", "pai", "pan", "pang", "pao", "pei", "pen", "peng", "pi", "pian", "piao", "pie", "pin", "ping", "po", "pou", "pu",
        "qi", "qia", "qian", "qiang", "qiao", "qie", "qin", "qing", "qiong", "qiu", "qu", "quan", "que", "qun",
        "ran", "rang", "rao", "re", "ren", "reng", "ri", "rong", "rou", "ru", "rua", "ruan", "rui", "run", "ruo",
        "sa", "sai", "san", "sang", "sao", "se", "sen", "seng", "si", "song", "sou", "su", "suan", "sui", "sun", "suo",
        "sha", "shai", "shan", "shang", "shao", "she", "shei", "shen", "sheng", "shi", "shou", "shu", "shua", "shuai", "shuan", "shuang", "shui", "shun", "shuo",
        "ta", "tai", "tan", "tang", "tao", "te", "teng", "ti", "tian", "tiao", "tie", "ting", "tong", "tou", "tu", "tuan", "tui", "tun", "tuo",
        "wa", "wai", "wan", "wang", "wei", "wen", "weng", "wo", "wu",
        "xi", "xia", "xian", "xiang", "xiao", "xie", "xin", "xing", "xiong", "xiu", "xu", "xuan", "xue", "xun",
        "ya", "yai", "yan", "yang", "yao", "ye", "yi", "yin", "ying", "yo", "yong", "you", "yu", "yuan", "yue", "yun",
        "za", "zai", "zan", "zang", "zao", "ze", "zei", "zen", "zeng", "zi", "zong", "zou", "zu", "zuan", "zui", "zun", "zuo",
        "zha", "zhai", "zhan", "zhang", "zhao", "zhe", "zhei", "zhen", "zheng", "zhi", "zhong", "zhou", "zhu", "zhua", "zhuai", "zhuan", "zhuang", "zhui", "zhun", "zhuo"
    )

    /**
     * 音节使用频率表。数值越大表示在现代汉语中越常用。
     * 基于常用汉字的拼音统计，用于 T9 歧义消解时选择默认音节。
     */
    private val syllableFrequency: Map<String, Int> by lazy {
        mapOf(
            // 超高频 (90-100): 对应"的是一不了在"等最常用字的音节
            "de" to 100, "shi" to 99, "yi" to 98, "bu" to 97, "le" to 96,
            "zai" to 95, "ren" to 94, "you" to 93, "wo" to 92, "ta" to 91,
            "zhe" to 90, "zhong" to 89, "da" to 88, "lai" to 87, "guo" to 86,
            "ge" to 85, "dao" to 84, "ye" to 83, "he" to 82, "shuo" to 81,
            // 高频 (60-80)
            "li" to 80, "men" to 79, "zi" to 78, "na" to 77, "jiu" to 76,
            "ma" to 75, "dui" to 74, "hai" to 73, "neng" to 72, "hao" to 71,
            "ni" to 70, "ke" to 69, "ba" to 68, "bei" to 67, "mei" to 66,
            "qi" to 65, "qu" to 64, "xiao" to 63, "me" to 62, "xie" to 61,
            "ji" to 60,
            // 较高频 (40-59)
            "hui" to 59, "kai" to 58, "tian" to 57, "jia" to 56, "xi" to 55,
            "xian" to 54, "wen" to 53, "xin" to 52, "zuo" to 51, "yin" to 50,
            "jin" to 49, "shu" to 48, "gong" to 47, "nian" to 46, "xue" to 45,
            "fei" to 44, "zhi" to 43, "jing" to 42, "zen" to 41, "ying" to 40,
            // 中频 (20-39)
            "gao" to 39, "dian" to 38, "wan" to 37, "hua" to 36, "dong" to 35,
            "fang" to 34, "zhen" to 33, "qing" to 32, "xiang" to 31, "yong" to 30,
            "rang" to 29, "xia" to 28, "hou" to 27, "shan" to 26, "cheng" to 25,
            "jian" to 24, "chang" to 23, "ru" to 22, "fa" to 21, "huan" to 20,
            // 较低频 (10-19)
            "di" to 19, "ming" to 18, "jue" to 17, "dan" to 16, "quan" to 15,
            "liang" to 14, "hen" to 13, "xing" to 12, "zhan" to 11, "kan" to 10,
            // 低频但常见 (1-9)
            "yuan" to 9, "ting" to 8, "guan" to 7, "fan" to 6, "ling" to 5,
            "ping" to 4, "qian" to 3, "zheng" to 2, "shen" to 1
        )
    }

    /**
     * 获取音节的频率权重。未在频率表中的音节返回 0。
     */
    fun getFrequency(pinyin: String): Int = syllableFrequency[pinyin] ?: 0

    /**
     * T9 数字序列 -> 合法拼音列表 的映射表。
     * key: 数字序列如 "9426"
     * value: 按频率降序排列的拼音列表如 ["xian", "zhan", "xiao", ...]
     */
    val t9ToPinyin: Map<String, List<String>> by lazy {
        val map = mutableMapOf<String, MutableList<String>>()
        for (pinyin in allPinyinSyllables) {
            val digits = pinyinToT9(pinyin) ?: continue
            map.getOrPut(digits) { mutableListOf() }.add(pinyin)
        }
        // 按频率降序排列每个冲突组
        map.mapValues { (_, list) ->
            list.sortedByDescending { getFrequency(it) }
        }
    }

    /** 将拼音转成 T9 数字序列 */
    private fun pinyinToT9(pinyin: String): String? {
        val sb = StringBuilder()
        for (ch in pinyin) {
            val digit = letterToDigit(ch) ?: return null
            sb.append(digit)
        }
        return sb.toString()
    }

    private fun letterToDigit(c: Char): Char? = when (c) {
        'a', 'b', 'c' -> '2'
        'd', 'e', 'f' -> '3'
        'g', 'h', 'i' -> '4'
        'j', 'k', 'l' -> '5'
        'm', 'n', 'o' -> '6'
        'p', 'q', 'r', 's' -> '7'
        't', 'u', 'v' -> '8'
        'w', 'x', 'y', 'z' -> '9'
        else -> null
    }

    /**
     * 根据 T9 数字序列，只返回精确匹配的拼音（完整音节），按频率降序排列。
     */
    fun lookupExact(digits: String): List<String> {
        return t9ToPinyin[digits] ?: emptyList()
    }

    /**
     * 词级 T9 override 表。
     *
     * 当完整的 T9 数字序列精确匹配某个条目时，直接返回预设的拼音切分，
     * 跳过 DP 音节级切分。这解决了单音节频率无法正确消歧的高频词问题，
     * 例如 943943 在音节级 DP 中会选 zhe'zhe 而非 xie'xie（谢谢）。
     *
     * 只收录"单音节频率会选错"的高频词，保持表尽量小。
     * key: 完整 T9 数字编码
     * value: 正确的拼音音节列表
     */
    val wordOverride: Map<String, List<String>> by lazy {
        mapOf(
            // ke 系列 (T9=53, le 频率高于 ke，导致"可"系列全部选错)
            "5394"    to listOf("ke", "yi"),      // 可以
            "536364"  to listOf("ke", "neng"),     // 可能
            "53744"   to listOf("ke", "shi"),      // 可是
            "5324"    to listOf("ke", "ai"),        // 可爱
            "5372"    to listOf("ke", "pa"),        // 可怕
            "53526"   to listOf("ke", "kao"),       // 可靠
            "53568"   to listOf("ke", "kou"),       // 可口
            // xie 系列 (T9=943, zhe 频率高于 xie)
            "943943"  to listOf("xie", "xie"),     // 谢谢
            // zen 系列 (T9=936, wen 频率高于 zen)
            "93663"   to listOf("zen", "me"),      // 怎么
            "9369264" to listOf("zen", "yang"),    // 怎样
            // yin 系列 (T9=946, xin 频率高于 yin)
            "946934"  to listOf("yin", "wei"),     // 因为
            "94624"   to listOf("yin", "ci"),      // 因此
            // kai 系列 (T9=524, lai 频率高于 kai)
            "524744"  to listOf("kai", "shi"),     // 开始
            "524946"  to listOf("kai", "xin"),     // 开心
            // xi 系列 (T9=94, yi 频率高于 xi)
            "944826"  to listOf("xi", "huan"),     // 喜欢
            // xian 系列 (T9=9426, xiao 频率高于 xian)
            "9426924" to listOf("xian", "zai"),    // 现在
            "942674364" to listOf("xian", "sheng"),// 先生
            // xue 系列
            "98394"   to listOf("xue", "xi"),      // 学习
            "9839426" to listOf("xue", "xiao"),    // 学校
            // yang 相关 (T9=9264, wang 频率高于 yang)
            "9439264" to listOf("zhe", "yang"),    // 这样
            "949264"  to listOf("yi", "yang"),      // 一样
            "629264"  to listOf("na", "yang"),      // 那样
            // wen 系列 (部分切分会出错)
            "936482"  to listOf("wen", "hua"),     // 文化
        )
    }
}
