package moji;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * MJ文字（文字情報基盤 / Moji-Joho Kiban）を扱う実験。
 *
 * <p>文字情報基盤では、行政が扱う漢字の各字形に「MJ文字図形名」（例: MJ026060）を割り当て、
 * それぞれを Unicode の「基底文字 ＋ 異体字セレクタ(IVS)」で実装している。
 * 同じ Unicode 基底文字でも IVS が違えば別の MJ 字形になる、という点が肝。
 *
 * <p>本物の対応表「MJ文字情報一覧表」は IPA（文字情報技術促進協議会）が CSV で配布している。
 * 列に MJ文字図形名 / 実装したUCS / 実装したMoji_Joho IVS などが並ぶ。ここでは同じ発想の
 * 小さなサンプル表で「IVS→MJ」「MJ→IVS」の相互引きを示す（データ値は説明用の例）。
 */
final class Mj {
    private Mj() {}

    /**
     * MJ 一覧表の1行に相当する。
     *
     * @param mjId       MJ文字図形名（例: "MJ026060"）
     * @param base       実装したUCS のコードポイント（基底の漢字）
     * @param ivsSelector Moji_Joho の異体字セレクタのコードポイント。無し（IVSを使わない実装）は -1。
     */
    record MjRecord(String mjId, int base, int ivsSelector) {
        /** この MJ 字形を表す Unicode 文字列（基底＋必要なら IVS）。 */
        String toText() {
            StringBuilder sb = new StringBuilder().appendCodePoint(base);
            if (ivsSelector >= 0) sb.appendCodePoint(ivsSelector);
            return sb.toString();
        }
        boolean usesIvs() { return ivsSelector >= 0; }
    }

    // --- 説明用のサンプル表（本番は CSV から load する想定） ---
    // 「葛」U+845B を、IVS 違いで別 MJ 字形として登録している例。
    private static final MjRecord[] SAMPLE = {
        new MjRecord("MJ-SAMPLE-01", 0x845B, -1),       // 葛（IVSなし実装）
        new MjRecord("MJ-SAMPLE-02", 0x845B, 0xE0100),  // 葛 + VS17
        new MjRecord("MJ-SAMPLE-03", 0x845B, 0xE0101),  // 葛 + VS18（下部が「ヒ」の字形など）
        new MjRecord("MJ-SAMPLE-04", 0x9AD9, -1),       // 髙（はしごだか）
        new MjRecord("MJ-SAMPLE-05", 0x908A, 0xE0100),  // 邊 の一字形
    };

    /** IVS 文字列（またはIVSなしの1文字）→ MJ文字図形名 の索引。 */
    private static Map<String, String> byText() {
        Map<String, String> m = new LinkedHashMap<>();
        for (MjRecord r : SAMPLE) m.put(r.toText(), r.mjId());
        return m;
    }

    static void run() {
        Text.section("MJ文字 / 文字情報基盤");

        Map<String, String> index = byText();

        System.out.println("  --- サンプル表 ---");
        for (MjRecord r : SAMPLE) {
            System.out.printf("    %-14s %s  [%s]  IVS=%s%n",
                r.mjId(), r.toText(), Text.codePointsHex(r.toText()),
                r.usesIvs() ? "VS" + Ivs.variationSelectorNumber(r.ivsSelector()) : "なし");
        }

        // ある入力文字列（IVS付き）がどの MJ 字形に当たるかを引く。
        System.out.println("  --- IVS付き入力 → MJ 逆引き ---");
        for (String input : new String[] {"葛", "葛󠄀", "葛󠄁", "髙"}) {
            String mj = index.getOrDefault(input, "(表に無し)");
            String baseOnly = Ivs.stripSelectors(input);
            System.out.printf("    入力=%-4s [%s]  → %-14s  基底のみ=%s(U+%04X)%n",
                input, Text.codePointsHex(input), mj, baseOnly, baseOnly.codePointAt(0));
        }

        System.out.println("  実データを使うには: IPA『MJ文字情報一覧表』CSV を読み、");
        System.out.println("  『実装したUCS』＋『実装したMoji_Joho』列から MjRecord を組み立てる。");
    }
}
