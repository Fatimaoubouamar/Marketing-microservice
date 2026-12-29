package ClientPackage;

import UtilPackage.MessageUtil;
import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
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

        // 1. Commandes à facturer {idCommande, nomClient, typeClient, aCodePromo, total}
        String[][] orders = {
                {"O001", "Ferdawes Omrani", "regular", "true", "40.00"},
                {"O002", "Faten Selmi", "regular", "true", "120.00"},
                {"O003", "Siwar Mrika", "vip", "true", "250.00"},
                {"O004", "Malek Ajmaoui", "vip", "true", "520.00"},
                {"O005", "Sami Trabelsi", "regular", "false", "90.00"}   // sans code promo : ignorée
        };

        String exchange_name = "rawOrdersExchange";
        for (String[] o : orders) {
            // 2. Corps du message : informations de la commande
            String msgToPublish = MessageUtil.build("orderId", o[0], "customerName", o[1], "total", o[4]);

            // 3. En-têtes (Headers) utilisés par RabbitMQ pour le routage
            Map<String, Object> headers = new HashMap<>();
            headers.put("customerType", o[2]);
            headers.put("hasPromo", o[3]);
            AMQP.BasicProperties props = new AMQP.BasicProperties.Builder()
                    .headers(headers)
                    .build();

            // 4. Envoi via le Headers Exchange (la clé de routage est ignorée)
            channel.basicPublish(exchange_name, "", props, msgToPublish.getBytes(StandardCharsets.UTF_8));

            // 5. Confirmation dans la console
            System.out.println("Raw order published: " + msgToPublish + " " + headers);
        }

        channel.close();
        connection.close();
    }
}
