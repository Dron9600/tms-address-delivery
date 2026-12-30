package kz.tms.common;

/** Телефоны хранятся в виде +7XXXXXXXXXX, вводить их можно с пробелами, скобками и через 8. */
public final class Phones {

    private Phones() {
    }

    public static String normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String phone = raw.replaceAll("[\\s()-]", "");
        return phone.matches("[78]\\d{10}") ? "+7" + phone.substring(1) : phone;
    }

    public static boolean isValid(String raw) {
        String phone = normalize(raw);
        return phone != null && phone.matches("\\+7\\d{10}");
    }
}
