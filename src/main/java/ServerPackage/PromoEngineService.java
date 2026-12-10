package ServerPackage;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeoutException;

public class PromoEngineService {
    public static void main(String[] args) throws IOException, TimeoutException {

        // --- CONFIGURATION DU CONSUMER - SUBSCRIBER (et PUBLISHER vers DiscountAppliedService) ---
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost("localhost");
        factory.setPort(5672);

        Connection connection = factory.newConnection();
        Channel channel = connection.createChannel();

        System.out.println("[Promo Engine Service] I'm waiting for new messages...\n");

        String enriched_exchange = "enrichedOrdersExchange";

        // La méthode basicConsume écoute une file d'attente existante (ici rawOrdersQueue)
        String queue_name = "rawOrdersQueue";
        channel.basicConsume(queue_name, true, ((consumerTag, message) -> {
            // 1. Conversion du message reçu (bytes) en texte lisible
            String body = new String(message.getBody());
            System.out.println("[Promo Engine Service] Raw order received : '" + body + "'");

            // 2. Récupération du total de la commande : "idCommande;nomClient;total"
            double total = Double.parseDouble(body.split(";")[2]);

            // 3. Calcul du niveau de remise selon le total
            String level;
            int percent;
            if (total < 50) { level = "none"; percent = 0; }
            else if (total < 150) { level = "standard"; percent = 5; }
            else if (total < 300) { level = "high"; percent = 10; }
            else { level = "premium"; percent = 15; }

            // 4. Copie des en-têtes reçus + ajout du niveau de remise
            Map<String, Object> headers = new HashMap<>();
            Map<String, Object> received = message.getProperties().getHeaders();
            if (received != null) {
                received.forEach((k, v) -> headers.put(k, v.toString()));
            }
            headers.put("discountLevel", level);
            AMQP.BasicProperties props = new AMQP.BasicProperties.Builder()
                    .headers(headers)
                    .build();

            // 5. Renvoi du message enrichi (avec le pourcentage) vers le service suivant
            String enrichedBody = body + ";" + percent;
            channel.basicPublish(enriched_exchange, "", props, enrichedBody.getBytes());
            System.out.println("[Promo Engine Service] Enriched message sent with discountLevel=" + level + "\n");
        }), consumerTag -> { /* Rien à faire si le consommateur est annulé */ });
    }
}
