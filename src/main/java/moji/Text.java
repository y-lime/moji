package moji;

import java.nio.charset.Charset;

/** 実験で使う小さな表示ヘルパー群。 */
final class Text {
    private Text() {}

    /** バイト列を "48 65 6C 6C 6F" のような大文字16進で返す。 */
    static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 3);
        for (byte b : bytes) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(String.format("%02X", b & 0xFF));
        }
        return sb.toString();
    }

    /** 文字列を "U+XXXX" のコードポイント列にする（サロゲートは1つの U+... に合成）。 */
    static String codePointsHex(String s) {
        StringBuilder sb = new StringBuilder();
        s.codePoints().forEach(cp -> {
            if (sb.length() > 0) sb.append(' ');
            sb.append(String.format("U+%04X", cp));
        });
        return sb.toString();
    }

    /** char 単位（UTF-16 コードユニット）を "\\uXXXX" 列にする。サロゲートも個別に見える。 */
    static String codeUnitsHex(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            if (i > 0) sb.append(' ');
            sb.append(String.format("\\u%04X", (int) s.charAt(i)));
        }
        return sb.toString();
    }

    static String encHex(String s, String charsetName) {
        return hex(s.getBytes(Charset.forName(charsetName)));
    }

    static void section(String title) {
        System.out.println();
        System.out.println("==== " + title + " ====");
    }

    static void kv(String key, Object value) {
        System.out.printf("  %-22s %s%n", key + ":", value);
    }
}
