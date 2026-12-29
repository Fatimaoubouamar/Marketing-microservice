package UtilPackage;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/** Annuaire des clients (dans un vrai projet, ce serait le service Utilisateur). */
public class Customers {

    public record Customer(int id, String name, String email, String type) {
        public boolean isVip() {
            return "vip".equals(type);
        }
    }

    private static final Map<Integer, Customer> DIRECTORY = new LinkedHashMap<>();

    static {
        add(1, "Ferdawes Omrani", "ferdawes.omrani@example.com", "regular");
        add(2, "Faten Selmi", "faten.selmi@example.com", "regular");
        add(3, "Siwar Mrika", "siwar.mrika@example.com", "vip");
        add(4, "Malek Ajmaoui", "malek.ajmaoui@example.com", "vip");
        add(5, "Sami Trabelsi", "sami.trabelsi@example.com", "regular");
    }

    private static void add(int id, String name, String email, String type) {
        DIRECTORY.put(id, new Customer(id, name, email, type));
    }

    public static Customer get(int id) {
        return DIRECTORY.getOrDefault(id, new Customer(id, "Client " + id, "client" + id + "@example.com", "regular"));
    }

    public static Collection<Customer> all() {
        return DIRECTORY.values();
    }
}
