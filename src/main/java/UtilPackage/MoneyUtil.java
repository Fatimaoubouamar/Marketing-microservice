package UtilPackage;

import java.util.Locale;

public class MoneyUtil {

    public static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    public static String fmt(double value) {
        return String.format(Locale.US, "%.2f", value);
    }
}
