package ClientPackage;

import UtilPackage.MessageUtil;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeoutException;

public class OrderSystem {

    private static final String EXCHANGE = "orderEventsExchange";

    // Envoie un message avec une clé de routage et affiche une confirmation
    private static void publish(Channel channel, String routingKey, String body) throws IOException, InterruptedException {
        channel.basicPublish(EXCHANGE, routingKey, null, body.getBytes(StandardCharsets.UTF_8));
        System.out.println("Message published [" + routingKey + "]: " + body);
        Thread.sleep(1000); // petite pause pour lire le résultat dans les autres consoles
    }

    public static void main(String[] args) throws IOException, TimeoutException, InterruptedException {

        // --- PRODUCTEUR (Publisher / Sender) ---
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost("localhost");
        factory.setPort(5672);

        Connection connection = factory.newConnection();
        Channel channel = connection.createChannel();

        // Le code WELCOME10 : -10%, 2 utilisations maximum, une seule fois par client
        // Le code BLACK20 : expiré

        // 1. Commande 101 de Ferdawes avec WELCOME10 -> acceptée
        publish(channel, "ORDER_WITH_PROMO", MessageUtil.build(
                "event", "ORDER_WITH_PROMO", "orderId", "101", "userId", "1", "promoCode", "WELCOME10", "total", "120.0"));

        // 2. Commande 102 de la même cliente avec le même code -> refusée (déjà utilisé)
        publish(channel, "ORDER_WITH_PROMO", MessageUtil.build(
                "event", "ORDER_WITH_PROMO", "orderId", "102", "userId", "1", "promoCode", "WELCOME10", "total", "80.0"));

        // 3. Commande 103 de Faten avec WELCOME10 -> acceptée, mais c'était la dernière utilisation (code épuisé)
        publish(channel, "ORDER_WITH_PROMO", MessageUtil.build(
                "event", "ORDER_WITH_PROMO", "orderId", "103", "userId", "2", "promoCode", "WELCOME10", "total", "200.0"));

        // 4. Commande 104 de Malek avec WELCOME10 -> refusée (limite atteinte)
        publish(channel, "ORDER_WITH_PROMO", MessageUtil.build(
                "event", "ORDER_WITH_PROMO", "orderId", "104", "userId", "4", "promoCode", "WELCOME10", "total", "90.0"));

        // 5. Commande 105 de Sami avec BLACK20 -> refusée (code expiré)
        publish(channel, "ORDER_WITH_PROMO", MessageUtil.build(
                "event", "ORDER_WITH_PROMO", "orderId", "105", "userId", "5", "promoCode", "BLACK20", "total", "150.0"));

        // 6. La commande 103 est annulée -> le code WELCOME10 est libéré
        publish(channel, "ORDER_CANCELLED", MessageUtil.build(
                "event", "ORDER_CANCELLED", "orderId", "103", "userId", "2"));

        // 7. Commande 101 livrée : Ferdawes gagne des points de fidélité
        publish(channel, "ORDER_COMPLETED", MessageUtil.build(
                "event", "ORDER_COMPLETED", "orderId", "101", "userId", "1", "total", "108.0"));

        // 8. Commande 106 livrée (client VIP, 650 DT) : points x2 -> un coupon de réduction
        publish(channel, "ORDER_COMPLETED", MessageUtil.build(
                "event", "ORDER_COMPLETED", "orderId", "106", "userId", "3", "total", "650.0"));

        // 9. Commande 107 livrée (client VIP, 1400 DT) : beaucoup de points -> un produit gratuit
        publish(channel, "ORDER_COMPLETED", MessageUtil.build(
                "event", "ORDER_COMPLETED", "orderId", "107", "userId", "4", "total", "1400.0"));

        channel.close();
        connection.close();
    }
}
