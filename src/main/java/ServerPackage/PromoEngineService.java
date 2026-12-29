package ServerPackage;

import UtilPackage.MessageUtil;
import UtilPackage.MoneyUtil;
import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeoutException;

/**
 * Moteur de remise : calcule la remise d'une commande selon son montant (et le type de client),
 * puis renvoie la commande enrichie vers le service de facturation.
 *   total < 50 : aucune remise     < 150 : 5%     < 300 : 10%     sinon : 15%   (+5% pour un client VIP)
 */
public class PromoEngineService {
    public static void main(String[] args) throws IOException, TimeoutException {

        // --- CONFIGURATION DU CONSUMER - SUBSCRIBER (et PUBLISHER vers DiscountAppliedService) ---
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost("localhost");
        factory.setPort(5672);

        Connection connection = factory.newConnection();
        Channel channel = connection.createChannel();

        System.out.println("[Promo Engine Service] I'm waiting for new messages...\n");

        String enriched_exchange = "enrichedOrdersExchange";

        channel.basicConsume("rawOrdersQueue", true, ((consumerTag, message) -> {
            try {
                // 1. Lecture de la commande : orderId, customerName, total
                String body = new String(message.getBody(), StandardCharsets.UTF_8);
                Map<String, String> m = MessageUtil.parse(body);
                double total = Double.parseDouble(m.get("total"));
                System.out.println("[Promo Engine Service] Raw order received : '" + body + "'");

                // 2. Type de client lu dans les en-têtes (Headers) du message
                Map<String, Object> received = message.getProperties().getHeaders();
                String customerType = "regular";
                if (received != null && received.get("customerType") != null) {
                    customerType = received.get("customerType").toString();
                }

                // 3. Calcul du niveau et du pourcentage de remise
                String level;
                int percent;
                if (total < 50) { level = "none"; percent = 0; }
                else if (total < 150) { level = "standard"; percent = 5; }
                else if (total < 300) { level = "high"; percent = 10; }
                else { level = "premium"; percent = 15; }
                if (!level.equals("none") && customerType.equals("vip")) {
                    percent += 5;   // bonus VIP
                }
                double discount = MoneyUtil.round2(total * percent / 100.0);
                double finalTotal = MoneyUtil.round2(total - discount);

                // 4. Copie des en-têtes reçus + ajout du niveau de remise
                Map<String, Object> headers = new HashMap<>();
                if (received != null) {
                    received.forEach((k, v) -> headers.put(k, v.toString()));
                }
                headers.put("discountLevel", level);
                AMQP.BasicProperties props = new AMQP.BasicProperties.Builder()
                        .headers(headers)
                        .build();

                // 5. Renvoi de la commande enrichie vers le service suivant
                String enrichedBody = body + ";" + MessageUtil.build(
                        "discountPercent", String.valueOf(percent),
                        "discountAmount", MoneyUtil.fmt(discount),
                        "finalTotal", MoneyUtil.fmt(finalTotal));
                channel.basicPublish(enriched_exchange, "", props, enrichedBody.getBytes(StandardCharsets.UTF_8));
                System.out.println("[Promo Engine Service] Enriched order sent (level=" + level + ", " + percent + "%)\n");
            } catch (Exception e) {
                System.out.println("[Promo Engine Service] Error: " + e);
            }
        }), consumerTag -> { /* Rien à faire si le consommateur est annulé */ });
    }
}
