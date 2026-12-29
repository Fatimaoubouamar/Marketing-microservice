package ServerPackage;

import UtilPackage.FileStore;
import UtilPackage.MessageUtil;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.TimeoutException;

/**
 * Service de facturation : reçoit les commandes avec une remise, affiche la facture
 * et l'enregistre dans output/invoices.csv.
 */
public class DiscountAppliedService {
    public static void main(String[] args) throws IOException, TimeoutException {

        // --- CONFIGURATION DU CONSUMER - SUBSCRIBER ---
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost("localhost");
        factory.setPort(5672);

        Connection connection = factory.newConnection();
        Channel channel = connection.createChannel();

        System.out.println("[Discount Applied Service] I'm waiting for new messages...\n");

        channel.basicConsume("discountAppliedQueue", true, ((consumerTag, message) -> {
            try {
                Map<String, String> m = MessageUtil.parse(new String(message.getBody(), StandardCharsets.UTF_8));
                System.out.println("[Discount Applied Service] Invoice for order " + m.get("orderId")
                        + " (" + m.get("customerName") + ")");
                System.out.println("    Total          : " + m.get("total") + " DT");
                System.out.println("    Discount       : " + m.get("discountPercent") + "% = -" + m.get("discountAmount") + " DT");
                System.out.println("    Amount to pay  : " + m.get("finalTotal") + " DT");
                System.out.println("    Headers        : " + message.getProperties().getHeaders() + "\n");
                FileStore.appendLog("invoices.csv", m.get("orderId") + ";" + m.get("customerName") + ";" + m.get("total")
                        + ";" + m.get("discountPercent") + ";" + m.get("discountAmount") + ";" + m.get("finalTotal"));
            } catch (Exception e) {
                System.out.println("[Discount Applied Service] Error: " + e);
            }
        }), consumerTag -> { /* Rien à faire si le consommateur est annulé */ });
    }
}
