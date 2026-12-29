package ServerPackage;

import UtilPackage.FileStore;
import UtilPackage.MessageUtil;
import UtilPackage.MoneyUtil;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.TimeoutException;

/**
 * Service Marketing : gère les codes promo.
 * Quand une commande arrive avec un code, il VÉRIFIE les règles (existence, expiration, une fois par client,
 * limite d'utilisations), puis il enregistre l'usage et prévient le client (PROMO_APPLIED ou PROMO_REJECTED).
 * Quand la dernière utilisation est consommée, il alerte l'équipe Marketing (PROMO_CODE_EXHAUSTED).
 * Si la commande est annulée, le code est libéré.
 * Les données sont sauvegardées dans output/promo_usage.properties.
 */
public class PromoUsageService {

    // Règle d'un code promo
    record PromoRule(int percent, int maxUsages, LocalDate expiry, boolean onePerUser) {}

    private static final Map<String, PromoRule> RULES = Map.of(
            "WELCOME10", new PromoRule(10, 2, LocalDate.of(2027, 12, 31), true),
            "BLACK20", new PromoRule(20, 100, LocalDate.of(2026, 11, 30), false));   // déjà expiré

    private static final FileStore STORE = new FileStore("promo_usage.properties");

    private static void publish(Channel channel, String exchange, String key, String body) throws IOException {
        channel.basicPublish(exchange, key, null, body.getBytes(StandardCharsets.UTF_8));
        System.out.println("[Promo Usage Service]   -> published " + key + " : " + body);
    }

    private static void applyPromo(Channel channel, Map<String, String> m) throws IOException {
        String orderId = m.get("orderId");
        String userId = m.get("userId");
        String code = m.get("promoCode").toUpperCase();
        double total = Double.parseDouble(m.get("total"));

        // Même message reçu deux fois : on ne traite pas deux fois la même commande
        if (STORE.has("order." + orderId)) {
            System.out.println("[Promo Usage Service] Order " + orderId + " already processed, ignored");
            return;
        }

        // 1. Vérification des règles
        PromoRule rule = RULES.get(code);
        String reason = null;
        if (rule == null) {
            reason = "code inconnu";
        } else if (rule.expiry().isBefore(LocalDate.now())) {
            reason = "code expiré le " + rule.expiry();
        } else if (rule.onePerUser() && STORE.has("user." + code + "." + userId)) {
            reason = "vous avez déjà utilisé ce code";
        } else if (STORE.getInt("count." + code) >= rule.maxUsages()) {
            reason = "limite d'utilisation atteinte";
        }

        // 2. Code refusé : on prévient le client
        if (reason != null) {
            System.out.println("[Promo Usage Service] Order " + orderId + " : code " + code + " REJECTED (" + reason + ")");
            publish(channel, "customerEventsExchange", "PROMO_REJECTED", MessageUtil.build(
                    "event", "PROMO_REJECTED", "userId", userId, "orderId", orderId, "code", code, "reason", reason));
            return;
        }

        // 3. Code accepté : on enregistre l'usage
        int count = STORE.getInt("count." + code) + 1;
        STORE.putInt("count." + code, count);
        STORE.put("user." + code + "." + userId, orderId);
        STORE.put("order." + orderId, code + ";" + userId);
        double discount = MoneyUtil.round2(total * rule.percent() / 100.0);
        System.out.println("[Promo Usage Service] Order " + orderId + " : code " + code + " APPLIED (" + count + "/"
                + rule.maxUsages() + " uses, discount " + MoneyUtil.fmt(discount) + " DT)");
        publish(channel, "customerEventsExchange", "PROMO_APPLIED", MessageUtil.build(
                "event", "PROMO_APPLIED", "userId", userId, "orderId", orderId, "code", code,
                "discountPercent", String.valueOf(rule.percent()), "discountAmount", MoneyUtil.fmt(discount)));

        // 4. Dernière utilisation : alerte envoyée à tous les services abonnés aux annonces (Fanout)
        if (count >= rule.maxUsages()) {
            publish(channel, "campaignEventsExchange", "PROMO_CODE_EXHAUSTED", MessageUtil.build(
                    "event", "PROMO_CODE_EXHAUSTED", "code", code, "maxUsages", String.valueOf(rule.maxUsages())));
        }
    }

    private static void releasePromo(Map<String, String> m) {
        String orderId = m.get("orderId");
        String saved = STORE.get("order." + orderId);   // "CODE;userId"
        if (saved == null) {
            System.out.println("[Promo Usage Service] Order " + orderId + " cancelled (no promo code to release)");
            return;
        }
        String[] parts = saved.split(";");
        String code = parts[0];
        String userId = parts[1];
        STORE.putInt("count." + code, Math.max(0, STORE.getInt("count." + code) - 1));
        STORE.remove("user." + code + "." + userId);
        STORE.remove("order." + orderId);
        System.out.println("[Promo Usage Service] Order " + orderId + " cancelled : code " + code
                + " released (" + STORE.getInt("count." + code) + "/" + RULES.get(code).maxUsages() + " uses)");
    }

    public static void main(String[] args) throws IOException, TimeoutException {

        // --- CONFIGURATION DU CONSUMER - SUBSCRIBER (et PUBLISHER vers les clients) ---
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost("localhost");
        factory.setPort(5672);

        Connection connection = factory.newConnection();
        Channel channel = connection.createChannel();

        System.out.println("[Promo Usage Service] I'm waiting for new messages...\n");

        channel.basicConsume("promoUsageQueue", true, ((consumerTag, message) -> {
            try {
                Map<String, String> m = MessageUtil.parse(new String(message.getBody(), StandardCharsets.UTF_8));
                // La clé de routage reçue dit de quel type de message il s'agit
                String routingKey = message.getEnvelope().getRoutingKey();
                if ("ORDER_WITH_PROMO".equals(routingKey)) {
                    applyPromo(channel, m);
                } else if ("ORDER_CANCELLED".equals(routingKey)) {
                    releasePromo(m);
                }
            } catch (Exception e) {
                System.out.println("[Promo Usage Service] Error: " + e);
            }
        }), consumerTag -> { /* Rien à faire si le consommateur est annulé */ });
    }
}
