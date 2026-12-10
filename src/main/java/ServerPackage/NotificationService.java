package ServerPackage;

import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import java.io.IOException;
import java.util.concurrent.TimeoutException;

public class NotificationService {
    public static void main(String[] args) throws IOException, TimeoutException {

        // --- CONFIGURATION DU CONSUMER - SUBSCRIBER ---
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost("localhost");
        factory.setPort(5672);

        Connection connection = factory.newConnection();
        Channel channel = connection.createChannel();

        System.out.println("[NotificationService] I'm waiting for new messages...\n");

        // La méthode basicConsume écoute une file d'attente existante (ici notificationQueue)
        String queue_name = "notificationQueue";
        channel.basicConsume(queue_name, true, ((consumerTag, message) -> {
            // Conversion du message reçu (bytes) en texte lisible
            System.out.println("[NotificationService] A message has been received : \n'" + new String(message.getBody()) + "'");
        }), consumerTag -> { /* Rien à faire si le consommateur est annulé */ });
    }
}
