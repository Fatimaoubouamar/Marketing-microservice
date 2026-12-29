package ServerPackage;

import UtilPackage.MessageUtil;
import UtilPackage.MoneyUtil;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeoutException;

/**
 * Service Catalogue : possède les produits et leurs prix.
 * Quand une campagne démarre, il baisse le prix des produits concernés ;
 * quand elle se termine, il remet les prix normaux.
 */
public class ProductCatalogService {

    static class Product {
        final String name;
        final double basePrice;
        double price;

        Product(String name, double basePrice) {
            this.name = name;
            this.basePrice = basePrice;
            this.price = basePrice;
        }
    }

    private static final Map<Integer, Product> CATALOG = new LinkedHashMap<>();

    static {
        CATALOG.put(1, new Product("Casque Bluetooth", 120.0));
        CATALOG.put(2, new Product("Clavier mécanique", 80.0));
        CATALOG.put(3, new Product("Souris sans fil", 40.0));
        CATALOG.put(4, new Product("Webcam HD", 95.0));
    }

    private static void printCatalog() {
        System.out.println("[Product Catalog Service] Current catalog:");
        for (Map.Entry<Integer, Product> e : CATALOG.entrySet()) {
            Product p = e.getValue();
            String promo = p.price < p.basePrice ? "   (promo, avant " + MoneyUtil.fmt(p.basePrice) + ")" : "";
            System.out.println(String.format(Locale.US, "    #%d %-20s %8.2f DT%s", e.getKey(), p.name, p.price, promo));
        }
        System.out.println();
    }

    private static void handleEvent(Map<String, String> m) {
        String event = m.get("event");
        if (!"CAMPAIGN_STARTED".equals(event) && !"CAMPAIGN_ENDED".equals(event)) {
            return; // les autres événements ne concernent pas le catalogue
        }
        boolean start = "CAMPAIGN_STARTED".equals(event);
        double percent = start ? Double.parseDouble(m.get("discountPercent")) : 0;
        for (String id : m.get("productIds").split(",")) {
            Product p = CATALOG.get(Integer.parseInt(id.trim()));
            if (p == null) {
                continue;
            }
            // Début : prix de base réduit du pourcentage ; fin : retour au prix de base
            p.price = start ? MoneyUtil.round2(p.basePrice * (1 - percent / 100.0)) : p.basePrice;
        }
        System.out.println("[Product Catalog Service] " + event + " : " + m.get("name"));
        printCatalog();
    }

    public static void main(String[] args) throws IOException, TimeoutException {

        // --- CONFIGURATION DU CONSUMER - SUBSCRIBER ---
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost("localhost");
        factory.setPort(5672);

        Connection connection = factory.newConnection();
        Channel channel = connection.createChannel();

        System.out.println("[Product Catalog Service] I'm waiting for new messages...\n");
        printCatalog();

        channel.basicConsume("catalogQueue", true, ((consumerTag, message) -> {
            try {
                handleEvent(MessageUtil.parse(new String(message.getBody(), StandardCharsets.UTF_8)));
            } catch (Exception e) {
                System.out.println("[Product Catalog Service] Error: " + e);
            }
        }), consumerTag -> { /* Rien à faire si le consommateur est annulé */ });
    }
}
