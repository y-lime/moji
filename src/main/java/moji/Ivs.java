package moji;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.List;

/**
 * IVS（Ideographic Variation Sequence / 異体字セレクタ）を扱う実験＆ユーティリティ。
 *
 * <p>異体字セレクタ（Variation Selector）は次の2ブロックに存在する:
 * <ul>
 *   <li>VS1–VS16 : U+FE00–U+FE0F（BMP）。VS15=U+FE0E は字形指定、VS16=U+FE0F は絵文字表示指定。</li>
 *   <li>VS17–VS256 : U+E0100–U+E01EF（追加特殊用途面）。IVD/IVS で漢字の字形を選ぶのに使う。
 *       文字情報基盤(MJ) の Moji_Joho コレクションや Adobe-Japan1 はこの範囲を使う。</li>
 * </ul>
 *
 * <p>IVS は「基底となる漢字1つ ＋ VS17–VS256 の異体字セレクタ1つ」の並び。
 * 例: 葛(U+845B) + U+E0100 と 葛(U+845B) + U+E0101 は、同じ「葛」だが
 * IVD 対応フォント（IPAmj明朝など）では別字形で表示される。
 */
final class Ivs {
    private Ivs() {}

    /** 異体字セレクタ全般（VS1–VS256）か。 */
    static boolean isVariationSelector(int cp) {
        return (cp >= 0xFE00 && cp <= 0xFE0F)      // VS1–VS16
            || (cp >= 0xE0100 && cp <= 0xE01EF);   // VS17–VS256
    }

    /** IVS で使う補助面の異体字セレクタ（VS17–VS256）か。 */
    static boolean isIdeographicVariationSelector(int cp) {
        return cp >= 0xE0100 && cp <= 0xE01EF;
    }

    /** 異体字セレクタの通し番号（VS1..VS256）を返す。該当しなければ -1。 */
    static int variationSelectorNumber(int cp) {
        if (cp >= 0xFE00 && cp <= 0xFE0F) return cp - 0xFE00 + 1;      // 1..16
        if (cp >= 0xE0100 && cp <= 0xE01EF) return cp - 0xE0100 + 17;  // 17..256
        return -1;
    }

    /** 基底文字1つ＋（あれば）直後の異体字セレクタ、を1単位として並べる。 */
    record Unit(int base, int selector) {
        boolean hasSelector() { return selector >= 0; }
        String text() {
            StringBuilder sb = new StringBuilder().appendCodePoint(base);
            if (hasSelector()) sb.appendCodePoint(selector);
            return sb.toString();
        }
        @Override public String toString() {
            String b = String.format("U+%04X", base);
            return hasSelector()
                ? String.format("%s + U+%04X(VS%d)", b, selector, variationSelectorNumber(selector))
                : b;
        }
    }

    /** 文字列を「基底＋異体字セレクタ」単位に分解する。 */
    static List<Unit> split(String s) {
        List<Unit> units = new ArrayList<>();
        int i = 0;
        while (i < s.length()) {
            int base = s.codePointAt(i);
            int next = i + Character.charCount(base);
            int selector = -1;
            if (next < s.length()) {
                int cp = s.codePointAt(next);
                if (isVariationSelector(cp)) {
                    selector = cp;
                    next += Character.charCount(cp);
                }
            }
            units.add(new Unit(base, selector));
            i = next;
        }
        return units;
    }

    /** 異体字セレクタを取り除いた（基底文字だけの）文字列。検索やキー化に使える。 */
    static String stripSelectors(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        s.codePoints().filter(cp -> !isVariationSelector(cp)).forEach(sb::appendCodePoint);
        return sb.toString();
    }

    static void run() {
        Text.section("IVS / 異体字セレクタ");

        // 葛 の2つの字形（IVD: Adobe-Japan1 では葛󠄀=CID..., MJ では別コレクション）。
        String katsuA = "葛󠄀"; // 葛 + U+E0100 (VS17)
        String katsuB = "葛󠄁"; // 葛 + U+E0101 (VS18)
        for (String s : new String[] {"葛", katsuA, katsuB}) {
            Text.kv("葛系列", s + "  code points=[" + Text.codePointsHex(s) + "]");
        }
        Text.kv("基底は同一か", Ivs.stripSelectors(katsuA).equals(Ivs.stripSelectors(katsuB)));
        Text.kv("素の equals", katsuA.equals(katsuB)); // false（VS が違う）

        // 分解して単位ごとに表示。
        String mixed = "山葛󠄁田"; // 山 / 葛+VS18 / 田
        System.out.println("  --- \"" + mixed + "\" を単位分解 ---");
        List<Unit> units = split(mixed);
        for (Unit u : units) {
            System.out.printf("    %-30s isIVS=%b%n",
                u, u.hasSelector() && isIdeographicVariationSelector(u.selector()));
        }
        Text.kv("見た目の文字数(単位)", units.size());
        Text.kv("String.length()", mixed.length());
        Text.kv("codePointCount", mixed.codePointCount(0, mixed.length()));

        // 参考: Java の書記素境界（grapheme）も基底+VS を1クラスタとして扱う。
        Text.kv("grapheme クラスタ数", graphemeCount(mixed));
    }

    /** BreakIterator による書記素クラスタ数（基底+異体字セレクタは1つに数えられる）。 */
    static int graphemeCount(String s) {
        BreakIterator it = BreakIterator.getCharacterInstance();
        it.setText(s);
        int count = 0;
        for (int end = it.next(); end != BreakIterator.DONE; end = it.next()) count++;
        return count;
    }
}
