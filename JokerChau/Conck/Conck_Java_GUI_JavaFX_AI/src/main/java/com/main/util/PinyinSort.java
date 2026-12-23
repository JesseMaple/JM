package com.main.util;

import net.sourceforge.pinyin4j.PinyinHelper;
import net.sourceforge.pinyin4j.format.HanyuPinyinCaseType;
import net.sourceforge.pinyin4j.format.HanyuPinyinOutputFormat;
import net.sourceforge.pinyin4j.format.HanyuPinyinToneType;
import net.sourceforge.pinyin4j.format.HanyuPinyinVCharType;

/** 姓名按拼音排序用的工具：汉字转换成拼音后再做字典序比较。 */
public final class PinyinSort {
    private static final HanyuPinyinOutputFormat FORMAT = new HanyuPinyinOutputFormat();

    static {
        FORMAT.setCaseType(HanyuPinyinCaseType.LOWERCASE);
        FORMAT.setToneType(HanyuPinyinToneType.WITHOUT_TONE);
        FORMAT.setVCharType(HanyuPinyinVCharType.WITH_V);
    }

    private PinyinSort() {}

    /** 把姓名转成小写拼音排序键；非汉字、数字等保留原样（拉丁字母转小写）。 */
    public static String sortKey(String name) {
        if (name == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char ch = name.charAt(i);
            if (Character.isWhitespace(ch)) continue;
            String pinyin = pinyinOf(ch);
            if (pinyin != null) {
                sb.append(pinyin.toLowerCase());
            } else {
                sb.append(Character.toLowerCase(ch));
            }
        }
        return sb.toString();
    }

    private static String pinyinOf(char ch) {
        try {
            String[] arr = PinyinHelper.toHanyuPinyinStringArray(ch, FORMAT);
            if (arr != null && arr.length > 0 && arr[0] != null && !arr[0].isEmpty()) {
                return arr[0];
            }
        } catch (Exception ignored) {
            // 非汉字或无法转换时保持原字符
        }
        return null;
    }

    /** A-Z 分组；数字、符号等非字母归到 #。 */
    public static char groupOf(String name) {
        String key = sortKey(name);
        if (key.isEmpty()) return '#';
        char c = key.charAt(0);
        return (c >= 'a' && c <= 'z') ? Character.toUpperCase(c) : '#';
    }

    /** 字母分组排序：A..Z 在前，# 在最后。 */
    public static int compareGroups(char a, char b) {
        if (a == b) return 0;
        if (a == '#') return 1;
        if (b == '#') return -1;
        return Character.compare(a, b);
    }

    /**
     * 姓名排序：先比较完整拼音键；拼音键完全相同时，大写字母的单词排在小写字母前面。
     */
    public static int compareNames(String a, String b) {
        String ka = sortKey(a);
        String kb = sortKey(b);
        int c = ka.compareTo(kb);
        if (c != 0) return c;
        return compareCaseAware(a == null ? "" : a, b == null ? "" : b);
    }

    private static int compareCaseAware(String a, String b) {
        int n = Math.min(a.length(), b.length());
        for (int i = 0; i < n; i++) {
            char ca = a.charAt(i);
            char cb = b.charAt(i);
            if (ca == cb) continue;
            char la = Character.toLowerCase(ca);
            char lb = Character.toLowerCase(cb);
            if (la == lb) {
                boolean ua = Character.isUpperCase(ca);
                boolean ub = Character.isUpperCase(cb);
                if (ua != ub) return ua ? -1 : 1;
            }
            return Character.compare(ca, cb);
        }
        return Integer.compare(a.length(), b.length());
    }
}
