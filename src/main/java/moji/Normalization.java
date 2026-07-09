package moji;

import java.text.Normalizer;

/**
 * Unicode 正規化の実験。NFC / NFD / NFKC / NFKD の違いを、
 * 濁点（結合文字）・全角/半角・互換文字で確認する。
 */
final class Normalization {
    private Normalization() {}

    static void run() {
        Text.section("Unicode 正規化 (NFC/NFD/NFKC/NFKD)");

        // 「が」は 単一の U+304C と、「か(U+304B)+濁点(U+3099)」の2通りで書ける。
        String composed = "が";        // が（合成済み）
        String decomposed = "が"; // か + 結合用濁点
        Text.kv("composed 'が'", Text.codePointsHex(composed) + " len=" + composed.length());
        Text.kv("decomposed 'が'", Text.codePointsHex(decomposed) + " len=" + decomposed.length());
        Text.kv("== 素の equals", composed.equals(decomposed)); // false!
        Text.kv("NFC後 equals",
            norm(composed, Normalizer.Form.NFC).equals(norm(decomposed, Normalizer.Form.NFC))); // true

        // 各フォームの結果を並べる。
        String[] samples = {"ｶﾞ", "①", "ﾊﾟｿｺﾝ", "㍿", "ＡＢＣ"};
        for (String s : samples) {
            System.out.println("  --- \"" + s + "\" (" + Text.codePointsHex(s) + ") ---");
            for (Normalizer.Form f : Normalizer.Form.values()) {
                String r = norm(s, f);
                System.out.printf("    %-5s %-8s %s%n", f, "\"" + r + "\"", Text.codePointsHex(r));
            }
        }
    }

    private static String norm(String s, Normalizer.Form form) {
        return Normalizer.normalize(s, form);
    }
}
