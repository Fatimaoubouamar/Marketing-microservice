package ClientPackage;

import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.concurrent.TimeoutException;

public class OrderSystem {
    public static void main(String[] args) throws IOException, TimeoutException {

        // --- PRODUCTEUR (Publisher / Sender) ---
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost("localhost");
        factory.setPort(5672);

        Connection connection = factory.newConnection();
        Channel channel = connection.createChannel();

        // 1. Création des messages à envoyer {clé de routage, description}
        String[][] requests = {
                {"ORDER_WITH_PROMO", "Commande 101 payée avec le code WELCOME10"},
                {"ORDER_COMPLETED", "Commande 101 livrée : ajouter des points de fidélité"},
                {"ORDER_CANCELLED", "Commande 102 annulée : libérer le code BLACK20"}
        };

        // 2. Envoi des messages via le Direct Exchange
        String exchange_name = "orderEventsExchange";
        for (String[] request : requests) {
            String routing_key = request[0];
            String msgToPublish = request[0] + " -> " + request[1] + " (" + LocalDateTime.now() + ")";
            channel.basicPublish(exchange_name, routing_key, null, msgToPublish.getBytes());

            // 3. Confirmation dans la console
            System.out.println("Message published: " + msgToPublish);
        }

        channel.close();
        connection.close();
    }
}
