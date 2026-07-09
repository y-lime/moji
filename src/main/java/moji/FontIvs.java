package moji;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * フォントファイル（TTF/TTC）の {@code cmap} を直接パースし、IVS（異体字セレクタ）を
 * 描き分けられるか＝ Unicode Variation Sequences 用の <b>format 14 サブテーブル</b>を
 * 持ち、指定の「基底＋セレクタ」に固有グリフを割り当てているかを判定する。
 *
 * <p>これが「Excel で開いて IVS が見えるか」の確定的な答えになる:
 * フォントに format 14 が無い／該当シーケンスが nonDefaultUVS に無ければ、
 * 何のフォントを指定しても異体字は基底と同じ字形にしかならない。
 *
 * 実行: {@code ./gradlew runFontIvs}
 */
public final class FontIvs {

    /** テストする基底漢字（代表的な IVS を持つ字）。 */
    private static final int[] TEST_BASES = {
        0x845B, // 葛
        0x908A, // 邊
        0x9089, // 邉
        0x8FBB, // 辻
        0x82A6, // 芦
        0x6E21, // 渡
    };

    // 調べる Windows 同梱フォント。
    private static final String[] FONT_FILES = {
        "C:/Windows/Fonts/BIZ-UDMinchoM.ttc",
        "C:/Windows/Fonts/msmincho.ttc",
        "C:/Windows/Fonts/yumin.ttf",
    };

    public static void main(String[] args) throws IOException {
        String[] files = args.length > 0 ? args : FONT_FILES;
        for (String f : files) {
            Path p = Path.of(f);
            if (!Files.exists(p)) {
                System.out.println("(見つからない) " + f);
                continue;
            }
            inspect(p);
        }
        System.out.println();
        System.out.println("凡例: 'VS17=有' はそのフォントが 葛+U+E0100 等に固有グリフを持つ意。");
        System.out.println("有 が並ぶフォントを Excel のセルに指定すれば、その IVS は描き分けられる。");
    }

    private static void inspect(Path path) throws IOException {
        byte[] font = Files.readAllBytes(path);
        Reader r = new Reader(font);

        long tag = r.u32(0);
        List<Long> sfntOffsets = new ArrayList<>();
        if (tag == 0x74746366L) { // 'ttcf' コレクション
            int numFonts = (int) r.u32(8);
            for (int i = 0; i < numFonts; i++) sfntOffsets.add(r.u32(12 + i * 4));
        } else {
            sfntOffsets.add(0L); // 単一フォント
        }

        System.out.println();
        System.out.println("==== " + path.getFileName() + " （" + sfntOffsets.size() + " 面） ====");
        for (int i = 0; i < sfntOffsets.size(); i++) {
            inspectSfnt(r, sfntOffsets.get(i), i);
        }
    }

    private static void inspectSfnt(Reader r, long sfntOff, int index) {
        int numTables = r.u16(sfntOff + 4);
        long cmapOff = -1;
        for (int i = 0; i < numTables; i++) {
            long rec = sfntOff + 12 + i * 16L;
            long recTag = r.u32(rec);
            if (recTag == 0x636D6170L) { // 'cmap'
                cmapOff = r.u32(rec + 8);
                break;
            }
        }
        String name = fontName(r, sfntOff);
        if (cmapOff < 0) {
            System.out.printf("  [%d] %-16s cmap なし%n", index, name);
            return;
        }

        // cmap 内の各サブテーブルから format 14 を探す。
        long f14 = findFormat14(r, cmapOff);
        if (f14 < 0) {
            System.out.printf("  [%d] %-16s IVS(format14)=無 → 異体字は描き分け不可%n", index, name);
            return;
        }

        // format 14 のセレクタ一覧と、各テスト基底の対応を集計。
        Format14 f = parseFormat14(r, f14);
        TreeSet<Integer> selectors = new TreeSet<>(f.selectors);
        String selRange = selectors.isEmpty() ? "-"
            : String.format("U+%04X..U+%04X (VS%d..%d, 計%d)",
                selectors.first(), selectors.last(),
                Ivs.variationSelectorNumber(selectors.first()),
                Ivs.variationSelectorNumber(selectors.last()),
                selectors.size());
        System.out.printf("  [%d] %-16s IVS(format14)=有  セレクタ: %s%n", index, name, selRange);

        for (int base : TEST_BASES) {
            StringBuilder sb = new StringBuilder();
            for (int sel : selectors) {
                if (f.hasNonDefault(sel, base)) {
                    if (sb.length() > 0) sb.append(' ');
                    sb.append("VS").append(Ivs.variationSelectorNumber(sel));
                }
            }
            System.out.printf("        %s(U+%04X): %s%n",
                new String(Character.toChars(base)), base,
                sb.length() == 0 ? "固有グリフ無し" : sb.toString());
        }
    }

    private static long findFormat14(Reader r, long cmapOff) {
        int numTables = r.u16(cmapOff + 2);
        for (int i = 0; i < numTables; i++) {
            long enc = cmapOff + 4 + i * 8L;
            long subOff = cmapOff + r.u32(enc + 4);
            if (r.u16(subOff) == 14) return subOff;
        }
        return -1;
    }

    /** format 14 サブテーブルを解析した結果。 */
    private static final class Format14 {
        final long base;                 // サブテーブル先頭
        final Reader r;
        final List<Integer> selectors = new ArrayList<>();
        final List<long[]> nonDefault = new ArrayList<>(); // [selector, tableOffset]

        Format14(Reader r, long base) { this.r = r; this.base = base; }

        boolean hasNonDefault(int selector, int unicodeValue) {
            for (long[] e : nonDefault) {
                if ((int) e[0] != selector) continue;
                long t = e[1];
                long n = r.u32(t);
                // 単純線形探索（テスト用途なので十分）。
                for (long j = 0; j < n; j++) {
                    long m = t + 4 + j * 5;
                    int uv = r.u24(m);
                    if (uv == unicodeValue) return true;
                }
            }
            return false;
        }
    }

    private static Format14 parseFormat14(Reader r, long off) {
        Format14 f = new Format14(r, off);
        long numRecords = r.u32(off + 6);
        for (long i = 0; i < numRecords; i++) {
            long rec = off + 10 + i * 11;
            int varSelector = r.u24(rec);
            long nonDefaultOff = r.u32(rec + 7);
            f.selectors.add(varSelector);
            if (nonDefaultOff != 0) {
                f.nonDefault.add(new long[] {varSelector, off + nonDefaultOff});
            }
        }
        return f;
    }

    /** name テーブルからフォント名（Full name / ID4）をざっくり取得。失敗時は "?"。 */
    private static String fontName(Reader r, long sfntOff) {
        int numTables = r.u16(sfntOff + 4);
        long nameOff = -1;
        for (int i = 0; i < numTables; i++) {
            long rec = sfntOff + 12 + i * 16L;
            if (r.u32(rec) == 0x6E616D65L) { nameOff = r.u32(rec + 8); break; } // 'name'
        }
        if (nameOff < 0) return "?";
        int count = r.u16(nameOff + 2);
        long storage = nameOff + r.u16(nameOff + 4);
        String fallback = "?";
        for (int i = 0; i < count; i++) {
            long rec = nameOff + 6 + i * 12L;
            int platformId = r.u16(rec);
            int nameId = r.u16(rec + 6);
            int len = r.u16(rec + 8);
            int strOff = r.u16(rec + 10);
            if (nameId != 4 && nameId != 1) continue;
            String s = readName(r, storage + strOff, len, platformId);
            if (s != null) {
                if (nameId == 4) return s; // Full name 優先
                fallback = s;
            }
        }
        return fallback;
    }

    private static String readName(Reader r, long off, int len, int platformId) {
        byte[] b = new byte[len];
        for (int i = 0; i < len; i++) b[i] = (byte) r.u8(off + i);
        // platform 0/3 は UTF-16BE、それ以外はラテン1近似。
        try {
            return (platformId == 0 || platformId == 3)
                ? new String(b, java.nio.charset.StandardCharsets.UTF_16BE)
                : new String(b, java.nio.charset.StandardCharsets.ISO_8859_1);
        } catch (Exception e) {
            return null;
        }
    }

    /** バイト配列をビッグエンディアンで読む小道具。 */
    private static final class Reader {
        final byte[] a;
        Reader(byte[] a) { this.a = a; }
        int u8(long i) { return a[(int) i] & 0xFF; }
        int u16(long i) { return (u8(i) << 8) | u8(i + 1); }
        int u24(long i) { return (u8(i) << 16) | (u8(i + 1) << 8) | u8(i + 2); }
        long u32(long i) { return ((long) u16(i) << 16) | u16(i + 2); }
    }
}
