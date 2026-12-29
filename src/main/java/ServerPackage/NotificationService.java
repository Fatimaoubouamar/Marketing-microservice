package ServerPackage;

import UtilPackage.Customers;
import UtilPackage.FileStore;
import UtilPackage.MessageUtil;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.TimeoutException;

/**
 * Service Notification : envoie les emails (simulés : affichés dans la console
 * et enregistrés dans output/notifications.log).
 * Il écoute DEUX files :
 *  - notificationQueue : annonces de campagne (Fanout) -> emails à tous les clients / alertes à l'équipe Marketing
 *  - customerNotificationQueue : messages destinés à un client précis (points, récompenses, codes promo)
 */
public class NotificationService {

    private static final String MARKETING_TEAM = "marketing@marketplace.tn";

    // Simulation de l'envoi d'un email
    private static void sendEmail(String to, String subject, String body) {
        System.out.println("[Notification Service] Email sent to " + to);
        System.out.println("    Subject: " + subject);
        System.out.println("    " + body + "\n");
        FileStore.appendLog("notifications.log",
                "[" + LocalDateTime.now().withNano(0) + "] TO: " + to + " | " + subject + " | " + body);
    }

    private static void handleCampaignEvent(Map<String, String> m) {
        switch (m.get("event")) {
            case "CAMPAIGN_STARTED" -> {
                // Un email personnalisé pour chaque client
                for (Customers.Customer c : Customers.all()) {
                    sendEmail(c.email(), "Nouvelle campagne : " + m.get("name"),
                            "Bonjour " + c.name() + ", profitez de -" + m.get("discountPercent")
                                    + "% sur une sélection de produits jusqu'au " + m.get("endDate") + " !");
                }
            }
            case "CAMPAIGN_ENDED" -> sendEmail(MARKETING_TEAM, "Campagne terminée : " + m.get("name"),
                    "La campagne " + m.get("name") + " est terminée. Les prix sont revenus à la normale.");
            case "PROMO_CODE_EXHAUSTED" -> sendEmail(MARKETING_TEAM, "ALERTE : code promo épuisé",
                    "Le code " + m.get("code") + " a atteint sa limite de " + m.get("maxUsages") + " utilisations.");
            default -> System.out.println("[Notification Service] Event ignored: " + m.get("event"));
        }
    }

    private static void handleCustomerEvent(Map<String, String> m) {
        Customers.Customer c = Customers.get(Integer.parseInt(m.get("userId")));
        switch (m.get("event")) {
            case "POINTS_ADDED" -> sendEmail(c.email(), "Vos points de fidélité",
                    "Bonjour " + c.name() + ", vous avez gagné " + m.get("points") + " points pour la commande "
                            + m.get("orderId") + ". Votre solde : " + m.get("balance") + " points.");
            case "REWARD_EARNED" -> sendEmail(c.email(), "Félicitations, une récompense pour vous !",
                    "Bonjour " + c.name() + ". " + m.get("description") + " Code : " + m.get("code")
                            + ". Il vous reste " + m.get("balance") + " points.");
            case "PROMO_APPLIED" -> sendEmail(c.email(), "Code promo appliqué",
                    "Bonjour " + c.name() + ", le code " + m.get("code") + " est appliqué à la commande "
                            + m.get("orderId") + " : -" + m.get("discountPercent") + "% soit "
                            + m.get("discountAmount") + " DT d'économie.");
            case "PROMO_REJECTED" -> sendEmail(c.email(), "Code promo non appliqué",
                    "Bonjour " + c.name() + ", le code " + m.get("code") + " n'a pas pu être appliqué à la commande "
                            + m.get("orderId") + " : " + m.get("reason") + ".");
            default -> System.out.println("[Notification Service] Event ignored: " + m.get("event"));
        }
    }

    public static void main(String[] args) throws IOException, TimeoutException {

        // --- CONFIGURATION DU CONSUMER - SUBSCRIBER ---
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost("localhost");
        factory.setPort(5672);

        Connection connection = factory.newConnection();
        Channel channel = connection.createChannel();

        System.out.println("[Notification Service] I'm waiting for new messages...\n");

        // File 1 : annonces de campagne
        channel.basicConsume("notificationQueue", true, ((consumerTag, message) -> {
            try {
                Map<String, String> m = MessageUtil.parse(new String(message.getBody(), StandardCharsets.UTF_8));
                handleCampaignEvent(m);
            } catch (Exception e) {
                System.out.println("[Notification Service] Error: " + e);
            }
        }), consumerTag -> { /* Rien à faire si le consommateur est annulé */ });

        // File 2 : messages destinés à un client
        channel.basicConsume("customerNotificationQueue", true, ((consumerTag, message) -> {
            try {
                Map<String, String> m = MessageUtil.parse(new String(message.getBody(), StandardCharsets.UTF_8));
                handleCustomerEvent(m);
            } catch (Exception e) {
                System.out.println("[Notification Service] Error: " + e);
            }
        }), consumerTag -> { /* Rien à faire si le consommateur est annulé */ });
    }
}
