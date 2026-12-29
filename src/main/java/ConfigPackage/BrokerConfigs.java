package ConfigPackage;

import com.rabbitmq.client.BuiltinExchangeType;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeoutException;

public class BrokerConfigs {
    public static void main(String[] args) throws IOException, TimeoutException {
        // 1. Création d'une instance de ConnectionFactory
        ConnectionFactory factory = new ConnectionFactory();
        // 2. Définition de l'adresse "localhost" du serveur RabbitMQ
        factory.setHost("localhost");
        // 3. Définition du port par défaut de RabbitMQ (5672 pour les connexions AMQP)
        factory.setPort(5672);

        // 4. Création d'une nouvelle connexion
        Connection connection = factory.newConnection();
        // 5. Ouverture d'un canal de communication (Channel)
        Channel channel = connection.createChannel();

        // =================================================================
        // PARTIE A : FANOUT -> annonces du service Marketing à tous les services
        //   événements : CAMPAIGN_STARTED, CAMPAIGN_ENDED, PROMO_CODE_EXHAUSTED
        // =================================================================
        String campaign_exchange = "campaignEventsExchange";
        channel.exchangeDeclare(campaign_exchange, BuiltinExchangeType.FANOUT, true);

        String notification_queue = "notificationQueue";   // emails aux clients / alertes marketing
        String catalog_queue = "catalogQueue";             // mise à jour des prix du catalogue
        String analytics_queue = "analyticsQueue";         // statistiques
        channel.queueDeclare(notification_queue, true, false, false, null);
        channel.queueDeclare(catalog_queue, true, false, false, null);
        channel.queueDeclare(analytics_queue, true, false, false, null);

        // Liaisons FANOUT : la clé de liaison est ignorée, chaque file reçoit TOUS les messages
        channel.queueBind(notification_queue, campaign_exchange, "");
        channel.queueBind(catalog_queue, campaign_exchange, "");
        channel.queueBind(analytics_queue, campaign_exchange, "");

        // =================================================================
        // PARTIE B : DIRECT -> événements du service Commande vers Marketing
        // =================================================================
        String order_exchange = "orderEventsExchange";
        channel.exchangeDeclare(order_exchange, BuiltinExchangeType.DIRECT, true);

        String promo_usage_queue = "promoUsageQueue";      // vérifie et enregistre les codes promo
        String loyalty_queue = "loyaltyQueue";             // points de fidélité
        channel.queueDeclare(promo_usage_queue, true, false, false, null);
        channel.queueDeclare(loyalty_queue, true, false, false, null);

        // Liaisons DIRECT : la clé de liaison doit être égale à la clé de routage du message
        channel.queueBind(promo_usage_queue, order_exchange, "ORDER_WITH_PROMO");
        channel.queueBind(promo_usage_queue, order_exchange, "ORDER_CANCELLED");
        channel.queueBind(loyalty_queue, order_exchange, "ORDER_COMPLETED");
        // Une même clé peut aussi alimenter une 2e file : les statistiques comptent les commandes livrées
        channel.queueBind(analytics_queue, order_exchange, "ORDER_COMPLETED");

        // =================================================================
        // PARTIE C : DIRECT -> messages destinés à UN client (envoyés par Fidélité et Promo)
        // =================================================================
        String customer_exchange = "customerEventsExchange";
        channel.exchangeDeclare(customer_exchange, BuiltinExchangeType.DIRECT, true);

        String customer_notification_queue = "customerNotificationQueue";
        channel.queueDeclare(customer_notification_queue, true, false, false, null);
        channel.queueBind(customer_notification_queue, customer_exchange, "POINTS_ADDED");
        channel.queueBind(customer_notification_queue, customer_exchange, "REWARD_EARNED");
        channel.queueBind(customer_notification_queue, customer_exchange, "PROMO_APPLIED");
        channel.queueBind(customer_notification_queue, customer_exchange, "PROMO_REJECTED");

        // =================================================================
        // PARTIE D : HEADERS -> calcul de la remise selon le montant et le type de client
        // =================================================================
        String raw_exchange = "rawOrdersExchange";
        String enriched_exchange = "enrichedOrdersExchange";
        channel.exchangeDeclare(raw_exchange, BuiltinExchangeType.HEADERS, true);
        channel.exchangeDeclare(enriched_exchange, BuiltinExchangeType.HEADERS, true);

        String raw_queue = "rawOrdersQueue";
        String discount_queue = "discountAppliedQueue";
        channel.queueDeclare(raw_queue, true, false, false, null);
        channel.queueDeclare(discount_queue, true, false, false, null);

        // rawOrdersQueue : x-match = all -> le message doit avoir hasPromo = "true"
        Map<String, Object> promoHeaders = new HashMap<>();
        promoHeaders.put("x-match", "all");
        promoHeaders.put("hasPromo", "true");
        channel.queueBind(raw_queue, raw_exchange, "", promoHeaders);

        // discountAppliedQueue : une liaison par niveau de remise autorisé
        // (le niveau "none" n'est pas listé : ces commandes restent au prix normal)
        String[] allowedLevels = {"standard", "high", "premium"};
        for (String level : allowedLevels) {
            Map<String, Object> bindLevel = new HashMap<>();
            bindLevel.put("x-match", "all");
            bindLevel.put("discountLevel", level);
            channel.queueBind(discount_queue, enriched_exchange, "", bindLevel);
        }

        // Affichage dans la console pour confirmer la configuration
        System.out.println("Exchanges, queues and bindings are successfully created!");

        // Fermeture du canal et de la connexion
        channel.close();
        connection.close();
    }
}
