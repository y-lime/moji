package moji;

import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

/**
 * 文字コード変換の実験。同じ文字列が UTF-8 / UTF-16 / Shift_JIS(MS932) / EUC-JP で
 * どんなバイト列になるか、そして変換できない文字（unmappable）の扱いを見る。
 */
final class Encodings {
    private Encodings() {}

    static void run() {
        Text.section("文字コード変換");

        String s = "あA𠮷";
        Text.kv("対象", s + "  (" + Text.codePointsHex(s) + ")");
        Text.kv("UTF-8", Text.encHex(s, "UTF-8"));
        Text.kv("UTF-16 (BOM付)", Text.encHex(s, "UTF-16"));
        Text.kv("UTF-16BE", Text.encHex(s, "UTF-16BE"));
        Text.kv("Shift_JIS", Text.encHex(s, "Shift_JIS"));
        Text.kv("windows-31j(MS932)", Text.encHex(s, "windows-31j"));
        Text.kv("EUC-JP", Text.encHex(s, "EUC-JP"));

        // ラウンドトリップ: UTF-8 で往復して一致するか。
        byte[] utf8 = s.getBytes(StandardCharsets.UTF_8);
        String back = new String(utf8, StandardCharsets.UTF_8);
        Text.kv("UTF-8 往復一致", s.equals(back));

        // Shift_JIS で表現できない文字を厳格モードでエンコードすると例外になる。
        System.out.println("  --- Shift_JIS で表現できない文字 ---");
        for (String t : new String[] {"髙", "𠮷", "①"}) {
            Text.kv(t + " " + Text.codePointsHex(t), strictEncodable(t, "Shift_JIS"));
        }
    }

    /** 指定エンコーディングに「置換なしで」エンコードできるか判定する。 */
    private static String strictEncodable(String s, String charsetName) {
        Charset cs = Charset.forName(charsetName);
        var encoder = cs.newEncoder()
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .onMalformedInput(CodingErrorAction.REPORT);
        try {
            encoder.encode(java.nio.CharBuffer.wrap(s));
            return "エンコード可";
        } catch (CharacterCodingException e) {
            return "エンコード不可 (" + e.getClass().getSimpleName() + ")";
        }
    }
}
