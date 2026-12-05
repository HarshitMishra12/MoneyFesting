package com.moneyfesting.backend.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Num {

    private Num() {}

    public static BigDecimal money(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP);
    }

    public static double r2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    public static double r2(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    /** 1234567.5 -> "₹12,34,567.50" (Indian digit grouping). */
    public static String inr(double v) {
        boolean neg = v < 0;
        String[] parts = String.format("%.2f", Math.abs(v)).split("\\.");
        String intPart = parts[0];
        StringBuilder sb = new StringBuilder();
        int len = intPart.length();
        if (len <= 3) {
            sb.append(intPart);
        } else {
            String last3 = intPart.substring(len - 3);
            String rest = intPart.substring(0, len - 3);
            StringBuilder g = new StringBuilder();
            for (int i = 0; i < rest.length(); i++) {
                if (i > 0 && (rest.length() - i) % 2 == 0) g.append(',');
                g.append(rest.charAt(i));
            }
            sb.append(g).append(',').append(last3);
        }
        return (neg ? "-" : "") + "₹" + sb + "." + parts[1];
    }
}
