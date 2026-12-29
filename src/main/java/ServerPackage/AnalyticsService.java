package ServerPackage;

import UtilPackage.FileStore;
import UtilPackage.MessageUtil;
import UtilPackage.MoneyUtil;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.TimeoutException;

/**
 * Service Statistiques : compte les campagnes, les codes épuisés, les commandes livrées et le chiffre d'affaires.
 * Il reçoit des messages de DEUX exchanges (Fanout des campagnes + Direct des commandes livrées).
 * Les compteurs sont sauvegardés dans output/analytics.properties.
 */
public class AnalyticsService {

    private static final FileStore STORE = new FileStore("analytics.properties");

    private static void handleEvent(Map<String, String> m) {
        switch (m.get("event")) {
            case "CAMPAIGN_STARTED" -> STORE.putInt("campaignsStarted", STORE.getInt("campaignsStarted") + 1);
            case "CAMPAIGN_ENDED" -> STORE.putInt("campaignsEnded", STORE.getInt("campaignsEnded") + 1);
            case "PROMO_CODE_EXHAUSTED" -> STORE.putInt("exhaustedCodes", STORE.getInt("exhaustedCodes") + 1);
            case "ORDER_COMPLETED" -> {
                STORE.putInt("ordersCompleted", STORE.getInt("ordersCompleted") + 1);
                double revenue = STORE.has("revenue") ? Double.parseDouble(STORE.get("revenue")) : 0.0;
                revenue += Double.parseDouble(m.get("total"));
                STORE.put("revenue", String.valueOf(MoneyUtil.round2(revenue)));
            }
            default -> {
                return;
            }
        }
        System.out.println("[Analytics Service] Dashboard after " + m.get("event") + ":");
        System.out.println("    Campaigns started : " + STORE.getInt("campaignsStarted"));
        System.out.println("    Campaigns ended   : " + STORE.getInt("campaignsEnded"));
        System.out.println("    Codes exhausted   : " + STORE.getInt("exhaustedCodes"));
        System.out.println("    Orders completed  : " + STORE.getInt("ordersCompleted"));
        System.out.println("    Revenue           : " + (STORE.has("revenue") ? STORE.get("revenue") : "0.0") + " DT\n");
    }

    public static void main(String[] args) throws IOException, TimeoutException {

        // --- CONFIGURATION DU CONSUMER - SUBSCRIBER ---
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost("localhost");
        factory.setPort(5672);

        Connection connection = factory.newConnection();
        Channel channel = connection.createChannel();

        System.out.println("[Analytics Service] I'm waiting for new messages...\n");

        channel.basicConsume("analyticsQueue", true, ((consumerTag, message) -> {
            try {
                handleEvent(MessageUtil.parse(new String(message.getBody(), StandardCharsets.UTF_8)));
            } catch (Exception e) {
                System.out.println("[Analytics Service] Error: " + e);
            }
        }), consumerTag -> { /* Rien à faire si le consommateur est annulé */ });
    }
}
