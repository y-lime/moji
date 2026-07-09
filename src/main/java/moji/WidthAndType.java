package moji;

import java.text.Normalizer;

/**
 * 全角/半角変換と Character クラスによる文字種判定の実験。
 * 全角半角の相互変換は NFKC/NFKD を土台に行える（ただし濁点の扱いに注意）。
 */
final class WidthAndType {
    private WidthAndType() {}

    static void run() {
        Text.section("全角/半角 と 文字種判定");

        // 半角→全角相当は個別対応が要るが、全角→半角の多くは NFKC で潰せる。
        String zenkaku = "ＡＢＣ１２３　カタカナ";
        String toHalf = Normalizer.normalize(zenkaku, Normalizer.Form.NFKC);
        Text.kv("全角", zenkaku);
        Text.kv("NFKC(→半角化)", toHalf);

        // 半角カナ→全角カナも NFKC で合成される（濁点も合成）。
        String hankakuKana = "ﾊﾟｿｺﾝ";
        Text.kv("半角カナ", hankakuKana + " (" + Text.codePointsHex(hankakuKana) + ")");
        Text.kv("NFKC", Normalizer.normalize(hankakuKana, Normalizer.Form.NFKC));

        // Character の各種判定。
        System.out.println("  --- Character 判定 ---");
        for (int cp : new int[] {'A', 'あ', '漢', '１', '　', '\t', 0x1F600 /*😀*/, 0x20BB7 /*𠮷*/}) {
            System.out.printf("    %-8s type=%-22s letter=%b ideographic=%b digit=%b space=%b%n",
                "U+" + Integer.toHexString(cp).toUpperCase() + " '" + new String(Character.toChars(cp)) + "'",
                typeName(Character.getType(cp)),
                Character.isLetter(cp),
                Character.isIdeographic(cp),
                Character.isDigit(cp),
                Character.isSpaceChar(cp));
        }
    }

    private static String typeName(int type) {
        return switch (type) {
            case Character.UPPERCASE_LETTER -> "UPPERCASE_LETTER";
            case Character.LOWERCASE_LETTER -> "LOWERCASE_LETTER";
            case Character.OTHER_LETTER -> "OTHER_LETTER";
            case Character.DECIMAL_DIGIT_NUMBER -> "DECIMAL_DIGIT_NUMBER";
            case Character.SPACE_SEPARATOR -> "SPACE_SEPARATOR";
            case Character.CONTROL -> "CONTROL";
            case Character.OTHER_SYMBOL -> "OTHER_SYMBOL";
            default -> "type#" + type;
        };
    }
}
