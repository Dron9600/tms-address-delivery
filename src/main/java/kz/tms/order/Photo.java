package kz.tms.order;

import kz.tms.common.RuleViolationException;

import java.nio.charset.StandardCharsets;

/** Фото вручения. Тип определяется по содержимому, а не по имени файла или заголовку браузера. */
public record Photo(byte[] content, String type) {

    public static Photo of(byte[] content) {
        return new Photo(content, detectType(content));
    }

    private static String detectType(byte[] bytes) {
        if (startsWith(bytes, 0, 0xFF, 0xD8, 0xFF)) {
            return "image/jpeg";
        }
        if (startsWith(bytes, 0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
            return "image/png";
        }
        if (bytes.length > 12 && "RIFF".equals(ascii(bytes, 0)) && "WEBP".equals(ascii(bytes, 8))) {
            return "image/webp";
        }
        throw new RuleViolationException("Приложите фото в формате JPEG, PNG или WebP.");
    }

    private static boolean startsWith(byte[] bytes, int offset, int... expected) {
        if (bytes.length < offset + expected.length) {
            return false;
        }
        for (int i = 0; i < expected.length; i++) {
            if ((bytes[offset + i] & 0xFF) != expected[i]) {
                return false;
            }
        }
        return true;
    }

    private static String ascii(byte[] bytes, int offset) {
        return new String(bytes, offset, 4, StandardCharsets.US_ASCII);
    }
}
