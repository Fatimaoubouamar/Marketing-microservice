package UtilPackage;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Les messages échangés sont du simple texte au format "cle=valeur;cle=valeur".
 * Exemple : event=ORDER_COMPLETED;orderId=101;userId=1;total=108.0
 */
public class MessageUtil {

    // build("event", "ORDER_COMPLETED", "orderId", "101") -> "event=ORDER_COMPLETED;orderId=101"
    public static String build(String... keyValues) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            if (sb.length() > 0) {
                sb.append(';');
            }
            sb.append(keyValues[i]).append('=').append(keyValues[i + 1]);
        }
        return sb.toString();
    }

    // parse("event=ORDER_COMPLETED;orderId=101") -> {event=ORDER_COMPLETED, orderId=101}
    public static Map<String, String> parse(String body) {
        Map<String, String> map = new LinkedHashMap<>();
        for (String part : body.split(";")) {
            int idx = part.indexOf('=');
            if (idx > 0) {
                map.put(part.substring(0, idx).trim(), part.substring(idx + 1).trim());
            }
        }
        return map;
    }
}
