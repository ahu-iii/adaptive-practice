package com.blaise.practice.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 分值的解析与显示（纯函数）。数据库里是 DECIMAL(5,1)：每题 0.5–100 分，最多一位小数。
 */
public final class Scores {

    public static final BigDecimal MIN = new BigDecimal("0.5");
    public static final BigDecimal MAX = new BigDecimal("100");

    private Scores() {
    }

    /** 合法返回分值（统一一位小数），不合法返回 null。全角数字和小数点也认。 */
    public static BigDecimal parse(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String s = text.strip().replace('．', '.').replace('。', '.');
        StringBuilder ascii = new StringBuilder();
        for (char c : s.toCharArray()) {
            ascii.append(c >= '０' && c <= '９' ? (char) (c - '０' + '0') : c);
        }
        BigDecimal value;
        try {
            value = new BigDecimal(ascii.toString());
        } catch (NumberFormatException e) {
            return null;
        }
        if (value.stripTrailingZeros().scale() > 1 || value.compareTo(MIN) < 0 || value.compareTo(MAX) > 0) {
            return null;
        }
        return value.setScale(1, RoundingMode.UNNECESSARY);
    }

    /** 20.0 → “20”，7.5 → “7.5”。 */
    public static String format(BigDecimal score) {
        if (score == null) {
            return "";
        }
        BigDecimal s = score.stripTrailingZeros();
        return s.scale() < 0 ? s.setScale(0).toPlainString() : s.toPlainString();
    }
}
