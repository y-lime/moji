package moji;

/**
 * char（UTF-16 コードユニット）とコードポイントの違いを見る実験。
 * サロゲートペア・絵文字・結合文字で length() がどうずれるかを確認する。
 */
final class CodePoints {
    private CodePoints() {}

    static void run() {
        Text.section("コードポイント / サロゲートペア");

        // 𠮷（つちよし, U+20BB7）は基本多言語面の外なのでサロゲートペア2 char になる。
        String tsuchiyoshi = "𠮷";
        Text.kv("文字", tsuchiyoshi);
        Text.kv("length()", tsuchiyoshi.length());                 // 2（char 数）
        Text.kv("codePointCount", tsuchiyoshi.codePointCount(0, tsuchiyoshi.length())); // 1
        Text.kv("code units", Text.codeUnitsHex(tsuchiyoshi));     // \uD842 \uDFB7
        Text.kv("code points", Text.codePointsHex(tsuchiyoshi));   // U+20BB7

        // 絵文字（家族）は複数コードポイント + ZWJ の連結。
        String family = "👨‍👩‍👧‍👦";
        Text.kv("family emoji", family);
        Text.kv("length()", family.length());
        Text.kv("codePointCount", family.codePointCount(0, family.length()));
        Text.kv("code points", Text.codePointsHex(family));

        // 正しい繰り返し方: char ではなくコードポイントで回す。
        System.out.println("  --- codePoints() で列挙 ---");
        "A𠮷あ".codePoints().forEach(cp ->
            System.out.printf("    U+%05X  %s  isBMP=%b%n",
                cp, new String(Character.toChars(cp)),
                Character.isBmpCodePoint(cp)));
    }
}
