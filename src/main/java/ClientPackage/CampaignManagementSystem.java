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

        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost("localhost");
        factory.setPort(5672);

        Connection connection = factory.newConnection();
        Channel channel = connection.createChannel();

        String exchange_name = "campaignEventsExchange";

        String started = MessageUtil.build(
                "event", "CAMPAIGN_STARTED",
                "campaignId", "1",
                "name", "Black Friday",
                "discountPercent", "20",
                "productIds", "1,2",
                "endDate", "2026-12-31");

        channel.basicPublish(exchange_name, "CAMPAIGN_STARTED", null, started.getBytes(StandardCharsets.UTF_8));
        System.out.println("Message published: " + started);

        System.out.println("\nRegardez les consommateurs (emails envoyés, prix du catalogue modifiés...).");
        System.out.println("Appuyez sur Entrée pour terminer la campagne...");
        System.in.read();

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
