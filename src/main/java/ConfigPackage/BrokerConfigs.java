package ConfigPackage;

import com.rabbitmq.client.BuiltinExchangeType;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeoutException;

public class BrokerConfigs {
    public static void main(String[] args) throws IOException, TimeoutException {

        ConnectionFactory factory = new ConnectionFactory();

        factory.setHost("localhost");

        factory.setPort(5672);

        Connection connection = factory.newConnection();

        Channel channel = connection.createChannel();

        String campaign_exchange = "campaignEventsExchange";
        channel.exchangeDeclare(campaign_exchange, BuiltinExchangeType.FANOUT, true);

        String notification_queue = "notificationQueue";
        String catalog_queue = "catalogQueue";
        String analytics_queue = "analyticsQueue";
        channel.queueDeclare(notification_queue, true, false, false, null);
        channel.queueDeclare(catalog_queue, true, false, false, null);
        channel.queueDeclare(analytics_queue, true, false, false, null);

        channel.queueBind(notification_queue, campaign_exchange, "");
        channel.queueBind(catalog_queue, campaign_exchange, "");
        channel.queueBind(analytics_queue, campaign_exchange, "");

        String order_exchange = "orderEventsExchange";
        channel.exchangeDeclare(order_exchange, BuiltinExchangeType.DIRECT, true);

        String promo_usage_queue = "promoUsageQueue";
        String loyalty_queue = "loyaltyQueue";
        channel.queueDeclare(promo_usage_queue, true, false, false, null);
        channel.queueDeclare(loyalty_queue, true, false, false, null);

        channel.queueBind(promo_usage_queue, order_exchange, "ORDER_WITH_PROMO");
        channel.queueBind(promo_usage_queue, order_exchange, "ORDER_CANCELLED");
        channel.queueBind(loyalty_queue, order_exchange, "ORDER_COMPLETED");

        channel.queueBind(analytics_queue, order_exchange, "ORDER_COMPLETED");

        String customer_exchange = "customerEventsExchange";
        channel.exchangeDeclare(customer_exchange, BuiltinExchangeType.DIRECT, true);

        String customer_notification_queue = "customerNotificationQueue";
        channel.queueDeclare(customer_notification_queue, true, false, false, null);
        channel.queueBind(customer_notification_queue, customer_exchange, "POINTS_ADDED");
        channel.queueBind(customer_notification_queue, customer_exchange, "REWARD_EARNED");
        channel.queueBind(customer_notification_queue, customer_exchange, "PROMO_APPLIED");
        channel.queueBind(customer_notification_queue, customer_exchange, "PROMO_REJECTED");

        String raw_exchange = "rawOrdersExchange";
        String enriched_exchange = "enrichedOrdersExchange";
        channel.exchangeDeclare(raw_exchange, BuiltinExchangeType.HEADERS, true);
        channel.exchangeDeclare(enriched_exchange, BuiltinExchangeType.HEADERS, true);

        String raw_queue = "rawOrdersQueue";
        String discount_queue = "discountAppliedQueue";
        channel.queueDeclare(raw_queue, true, false, false, null);
        channel.queueDeclare(discount_queue, true, false, false, null);

        Map<String, Object> promoHeaders = new HashMap<>();
        promoHeaders.put("x-match", "all");
        promoHeaders.put("hasPromo", "true");
        channel.queueBind(raw_queue, raw_exchange, "", promoHeaders);

        String[] allowedLevels = {"standard", "high", "premium"};
        for (String level : allowedLevels) {
            Map<String, Object> bindLevel = new HashMap<>();
            bindLevel.put("x-match", "all");
            bindLevel.put("discountLevel", level);
            channel.queueBind(discount_queue, enriched_exchange, "", bindLevel);
        }

        System.out.println("Exchanges, queues and bindings are successfully created!");

        channel.close();
        connection.close();
    }
}
