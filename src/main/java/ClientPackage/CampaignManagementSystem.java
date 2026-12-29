package ClientPackage;

import UtilPackage.MessageUtil;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeoutException;

public class CampaignManagementSystem {
    public static void main(String[] args) throws IOException, TimeoutException {

        // --- PRODUCTEUR (Publisher / Sender) ---
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost("localhost");
        factory.setPort(5672);

        Connection connection = factory.newConnection();
        Channel channel = connection.createChannel();

        String exchange_name = "campaignEventsExchange";

        // 1. L'équipe Marketing lance la campagne Black Friday : -20% sur les produits 1 et 2
        String started = MessageUtil.build(
                "event", "CAMPAIGN_STARTED",
                "campaignId", "1",
                "name", "Black Friday",
                "discountPercent", "20",
                "productIds", "1,2",
                "endDate", "2026-12-31");
        // La clé de routage (2e paramètre) est ignorée par un exchange Fanout
        channel.basicPublish(exchange_name, "CAMPAIGN_STARTED", null, started.getBytes(StandardCharsets.UTF_8));
        System.out.println("Message published: " + started);

        // 2. On attend l'appui sur Entrée pour simuler la fin de la campagne
        System.out.println("\nRegardez les consommateurs (emails envoyés, prix du catalogue modifiés...).");
        System.out.println("Appuyez sur Entrée pour terminer la campagne...");
        System.in.read();

        // 3. Fin de la campagne : les prix du catalogue doivent revenir à la normale
        String ended = MessageUtil.build(
                "event", "CAMPAIGN_ENDED",
                "campaignId", "1",
                "name", "Black Friday",
                "productIds", "1,2");
        channel.basicPublish(exchange_name, "CAMPAIGN_ENDED", null, ended.getBytes(StandardCharsets.UTF_8));
        System.out.println("Message published: " + ended);

        channel.close();
        connection.close();
    }
}
