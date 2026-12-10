package ClientPackage;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeoutException;

public class OrderPromoRequestClient {
    public static void main(String[] args) throws IOException, TimeoutException {

        // --- PRODUCTEUR (Publisher / Sender) ---
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost("localhost");
        factory.setPort(5672);

        Connection connection = factory.newConnection();
        Channel channel = connection.createChannel();

        // 1. Création des commandes brutes {idCommande, nomClient, typeClient, aCodePromo, total}
        String[][] orders = {
                {"O001", "Ferdawes Omrani", "new", "true", "40.00"},
                {"O002", "Faten Selmi", "regular", "true", "120.00"},
                {"O003", "Siwar Mrika", "vip", "true", "250.00"},
                {"O004", "Malek Ajmaoui", "vip", "true", "520.00"},
                {"O005", "Sami Trabelsi", "regular", "false", "90.00"}   // sans code promo : sera ignorée
        };

        String exchange_name = "rawOrdersExchange";
        for (String[] o : orders) {
            // 2. Corps du message : informations de la commande
            String msgToPublish = o[0] + ";" + o[1] + ";" + o[4];

            // 3. En-têtes (Headers) supplémentaires pour permettre le filtrage
            Map<String, Object> headers = new HashMap<>();
            headers.put("customerType", o[2]);
            headers.put("hasPromo", o[3]);
            AMQP.BasicProperties props = new AMQP.BasicProperties.Builder()
                    .headers(headers)
                    .build();

            // 4. Envoi du message via le Headers Exchange (la clé de routage est ignorée)
            channel.basicPublish(exchange_name, "", props, msgToPublish.getBytes());

            // 5. Confirmation dans la console
            System.out.println("Raw order published: " + msgToPublish + " " + headers);
        }

        channel.close();
        connection.close();
    }
}
