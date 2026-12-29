package ServerPackage;

import UtilPackage.MessageUtil;
import UtilPackage.MoneyUtil;
import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeoutException;

public class PromoEngineService {
    public static void main(String[] args) throws IOException, TimeoutException {

        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost("localhost");
        factory.setPort(5672);

        Connection connection = factory.newConnection();
        Channel channel = connection.createChannel();

        System.out.println("[Promo Engine Service] I'm waiting for new messages...\n");

        String enriched_exchange = "enrichedOrdersExchange";

        channel.basicConsume("rawOrdersQueue", true, ((consumerTag, message) -> {
            try {

                String body = new String(message.getBody(), StandardCharsets.UTF_8);
                Map<String, String> m = MessageUtil.parse(body);
                double total = Double.parseDouble(m.get("total"));
                System.out.println("[Promo Engine Service] Raw order received : '" + body + "'");

                Map<String, Object> received = message.getProperties().getHeaders();
                String customerType = "regular";
                if (received != null && received.get("customerType") != null) {
                    customerType = received.get("customerType").toString();
                }

                String level;
                int percent;
                if (total < 50) { level = "none"; percent = 0; }
                else if (total < 150) { level = "standard"; percent = 5; }
                else if (total < 300) { level = "high"; percent = 10; }
                else { level = "premium"; percent = 15; }
                if (!level.equals("none") && customerType.equals("vip")) {
                    percent += 5;
                }
                double discount = MoneyUtil.round2(total * percent / 100.0);
                double finalTotal = MoneyUtil.round2(total - discount);

                Map<String, Object> headers = new HashMap<>();
                if (received != null) {
                    received.forEach((k, v) -> headers.put(k, v.toString()));
                }
                headers.put("discountLevel", level);
                AMQP.BasicProperties props = new AMQP.BasicProperties.Builder()
                        .headers(headers)
                        .build();

                String enrichedBody = body + ";" + MessageUtil.build(
                        "discountPercent", String.valueOf(percent),
                        "discountAmount", MoneyUtil.fmt(discount),
                        "finalTotal", MoneyUtil.fmt(finalTotal));
                channel.basicPublish(enriched_exchange, "", props, enrichedBody.getBytes(StandardCharsets.UTF_8));
                System.out.println("[Promo Engine Service] Enriched order sent (level=" + level + ", " + percent + "%)\n");
            } catch (Exception e) {
                System.out.println("[Promo Engine Service] Error: " + e);
            }
        }), consumerTag -> {  });
    }
}
