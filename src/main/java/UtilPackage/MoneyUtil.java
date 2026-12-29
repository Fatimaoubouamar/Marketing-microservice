package UtilPackage;

import java.util.Locale;

public class MoneyUtil {

    // Arrondi à 2 décimales : 12.3456 -> 12.35
    public static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    // Texte avec 2 décimales et un point : 12.3 -> "12.30"
    public static String fmt(double value) {
        return String.format(Locale.US, "%.2f", value);
    }
}
