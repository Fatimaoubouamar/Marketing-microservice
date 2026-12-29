package ClientPackage;

import UtilPackage.MessageUtil;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeoutException;

public class OrderSystem {

    private static final String EXCHANGE = "orderEventsExchange";

    private static void publish(Channel channel, String routingKey, String body) throws IOException, InterruptedException {
        channel.basicPublish(EXCHANGE, routingKey, null, body.getBytes(StandardCharsets.UTF_8));
        System.out.println("Message published [" + routingKey + "]: " + body);
        Thread.sleep(1000);
    }

    public static void main(String[] args) throws IOException, TimeoutException, InterruptedException {

        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost("localhost");
        factory.setPort(5672);

        Connection connection = factory.newConnection();
        Channel channel = connection.createChannel();

        publish(channel, "ORDER_WITH_PROMO", MessageUtil.build(
                "event", "ORDER_WITH_PROMO", "orderId", "101", "userId", "1", "promoCode", "WELCOME10", "total", "120.0"));

        publish(channel, "ORDER_WITH_PROMO", MessageUtil.build(
                "event", "ORDER_WITH_PROMO", "orderId", "102", "userId", "1", "promoCode", "WELCOME10", "total", "80.0"));

        publish(channel, "ORDER_WITH_PROMO", MessageUtil.build(
                "event", "ORDER_WITH_PROMO", "orderId", "103", "userId", "2", "promoCode", "WELCOME10", "total", "200.0"));

        publish(channel, "ORDER_WITH_PROMO", MessageUtil.build(
                "event", "ORDER_WITH_PROMO", "orderId", "104", "userId", "4", "promoCode", "WELCOME10", "total", "90.0"));

        publish(channel, "ORDER_WITH_PROMO", MessageUtil.build(
                "event", "ORDER_WITH_PROMO", "orderId", "105", "userId", "5", "promoCode", "BLACK20", "total", "150.0"));

        publish(channel, "ORDER_CANCELLED", MessageUtil.build(
                "event", "ORDER_CANCELLED", "orderId", "103", "userId", "2"));

        publish(channel, "ORDER_COMPLETED", MessageUtil.build(
                "event", "ORDER_COMPLETED", "orderId", "101", "userId", "1", "total", "108.0"));

        publish(channel, "ORDER_COMPLETED", MessageUtil.build(
                "event", "ORDER_COMPLETED", "orderId", "106", "userId", "3", "total", "650.0"));

        publish(channel, "ORDER_COMPLETED", MessageUtil.build(
                "event", "ORDER_COMPLETED", "orderId", "107", "userId", "4", "total", "1400.0"));

        channel.close();
        connection.close();
    }
}
