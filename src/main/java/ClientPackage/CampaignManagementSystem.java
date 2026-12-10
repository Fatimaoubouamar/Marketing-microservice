package ClientPackage;

import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.concurrent.TimeoutException;

public class CampaignManagementSystem {
    public static void main(String[] args) throws IOException, TimeoutException {

        // --- PRODUCTEUR (Publisher / Sender) ---
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost("localhost");
        factory.setPort(5672);

        Connection connection = factory.newConnection();
        Channel channel = connection.createChannel();

        // 1. Création des messages à envoyer {événement, description}
        String[][] events = {
                {"CAMPAIGN_CREATED", "Nouvelle campagne créée : Black Friday"},
                {"PROMO_CODE_CREATED", "Nouveau code promo WELCOME10 (-10%)"},
                {"CAMPAIGN_STARTED", "La campagne Black Friday a démarré"},
                {"CAMPAIGN_ENDED", "La campagne Black Friday est terminée"}
        };

        // 2. Envoi des messages via le Fanout Exchange
        String exchange_name = "campaignEventsExchange";
        for (String[] event : events) {
            String routing_key = event[0]; // ignorée par un Fanout
            String msgToPublish = event[0] + " -> " + event[1] + " (" + LocalDateTime.now() + ")";
            channel.basicPublish(exchange_name, routing_key, null, msgToPublish.getBytes());

            // 3. Confirmation dans la console
            System.out.println("Message published: " + msgToPublish);
        }

        channel.close();
        connection.close();
    }
}
