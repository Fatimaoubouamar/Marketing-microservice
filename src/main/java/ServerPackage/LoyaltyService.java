package ServerPackage;

import UtilPackage.Customers;
import UtilPackage.FileStore;
import UtilPackage.MessageUtil;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.TimeoutException;

/**
 * Service Fidélité : à chaque commande livrée,
 *  - ajoute des points (1 point par 10 DT dépensés, doublés pour les clients VIP) ;
 *  - prévient le client (POINTS_ADDED) ;
 *  - si le solde atteint un palier, offre une récompense et déduit les points (REWARD_EARNED) :
 *        250 points -> un produit gratuit ;   100 points -> un coupon de 10%.
 * Les points sont sauvegardés dans output/loyalty.properties.
 */
public class LoyaltyService {

    private static final int COUPON_AT = 100;
    private static final int FREE_PRODUCT_AT = 250;

    private static final FileStore STORE = new FileStore("loyalty.properties");

    private static void publish(Channel channel, String key, String body) throws IOException {
        channel.basicPublish("customerEventsExchange", key, null, body.getBytes(StandardCharsets.UTF_8));
        System.out.println("[Loyalty Service]   -> published " + key + " : " + body);
    }

    private static void handleOrderCompleted(Channel channel, Map<String, String> m) throws IOException {
        String orderId = m.get("orderId");
        int userId = Integer.parseInt(m.get("userId"));
        double total = Double.parseDouble(m.get("total"));

        // Une commande ne donne des points qu'une seule fois
        if (STORE.has("order." + orderId)) {
            System.out.println("[Loyalty Service] Order " + orderId + " already processed, ignored");
            return;
        }
        STORE.put("order." + orderId, "done");

        // 1. Calcul et ajout des points
        Customers.Customer customer = Customers.get(userId);
        int points = (int) (total / 10);
        if (customer.isVip()) {
            points *= 2;
        }
        int balance = STORE.getInt("points." + userId) + points;
        STORE.putInt("points." + userId, balance);
        System.out.println("[Loyalty Service] " + customer.name() + " : +" + points + " points (balance " + balance + ")");
        publish(channel, "POINTS_ADDED", MessageUtil.build(
                "event", "POINTS_ADDED", "userId", String.valueOf(userId), "orderId", orderId,
                "points", String.valueOf(points), "balance", String.valueOf(balance)));

        // 2. Un palier est-il atteint ?
        String rewardType = null;
        String description = null;
        String codePrefix = null;
        if (balance >= FREE_PRODUCT_AT) {
            rewardType = "FREE_PRODUCT";
            description = "Vous avez gagné un produit gratuit : une Souris sans fil !";
            codePrefix = "FREE";
            balance -= FREE_PRODUCT_AT;
        } else if (balance >= COUPON_AT) {
            rewardType = "COUPON";
            description = "Vous avez gagné un coupon de 10% sur votre prochaine commande.";
            codePrefix = "FID10";
            balance -= COUPON_AT;
        }
        if (rewardType == null) {
            return;
        }

        // 3. Récompense : on déduit les points et on prévient le client
        int rewardNumber = STORE.getInt("rewards." + userId) + 1;
        STORE.putInt("rewards." + userId, rewardNumber);
        STORE.putInt("points." + userId, balance);
        String code = codePrefix + "-U" + userId + "-" + rewardNumber;
        System.out.println("[Loyalty Service] " + customer.name() + " : reward " + rewardType + " (" + code
                + "), new balance " + balance);
        publish(channel, "REWARD_EARNED", MessageUtil.build(
                "event", "REWARD_EARNED", "userId", String.valueOf(userId), "rewardType", rewardType,
                "description", description, "code", code, "balance", String.valueOf(balance)));
    }

    public static void main(String[] args) throws IOException, TimeoutException {

        // --- CONFIGURATION DU CONSUMER - SUBSCRIBER (et PUBLISHER vers le client) ---
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost("localhost");
        factory.setPort(5672);

        Connection connection = factory.newConnection();
        Channel channel = connection.createChannel();

        System.out.println("[Loyalty Service] I'm waiting for new messages...\n");

        channel.basicConsume("loyaltyQueue", true, ((consumerTag, message) -> {
            try {
                handleOrderCompleted(channel, MessageUtil.parse(new String(message.getBody(), StandardCharsets.UTF_8)));
            } catch (Exception e) {
                System.out.println("[Loyalty Service] Error: " + e);
            }
        }), consumerTag -> { /* Rien à faire si le consommateur est annulé */ });
    }
}
