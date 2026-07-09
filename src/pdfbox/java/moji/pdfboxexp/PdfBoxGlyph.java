package moji.pdfboxexp;

import java.awt.geom.GeneralPath;
import java.awt.geom.PathIterator;
import java.io.File;
import java.nio.file.Files;

import org.apache.fontbox.ttf.CmapLookup;
import org.apache.fontbox.ttf.GlyphData;
import org.apache.fontbox.ttf.TrueTypeFont;
import org.apache.fontbox.ttf.TTFParser;
import org.apache.pdfbox.io.RandomAccessReadBufferedFile;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

/**
 * PDFBox で IVS(MJ) の異体字を実際に描く実験。{@code showText} は format 14 を無視するため
 * IVS で字形選択できないが、<b>format 14 テーブルから変体字の glyph ID を自前で取得</b>し、
 * その<b>グリフ輪郭をベクターパスとして描画</b>すれば MJ 異体字を PDF に出せる。
 *
 * <p>あわせて、PDType0Font によるフォント埋め込み（サブセット）も行い、
 * 「埋め込みは済んでいる／足りないのはグリフ選択だった」ことを示す。
 *
 * 実行: {@code ./gradlew runPdfBoxGlyph}
 */
public final class PdfBoxGlyph {

    private static final String FONT_PATH = "C:/Windows/Fonts/ipamjm.ttf";

    public static void main(String[] args) throws Exception {
        int base = 0x845B;      // 葛
        int selector = 0xE0102; // VS19（Moji_Joho）

        byte[] fontBytes = Files.readAllBytes(new File(FONT_PATH).toPath());

        try (TrueTypeFont ttf = new TTFParser().parse(new RandomAccessReadBufferedFile(new File(FONT_PATH)))) {
            int unitsPerEm = ttf.getUnitsPerEm();
            CmapLookup cmap = ttf.getUnicodeCmapLookup();

            int baseGid = cmap.getGlyphId(base);                 // 通常 cmap の既定グリフ
            int variantGid = variantGid(fontBytes, base, selector); // format 14 の異体字グリフ

            System.out.println("unitsPerEm    : " + unitsPerEm);
            System.out.printf("葛(U+%04X) 既定GID      = %d%n", base, baseGid);
            System.out.printf("葛+VS19 の異体字GID     = %d%n", variantGid);
            System.out.println("GID が異なる  : " + (baseGid != variantGid)
                + " → showText では選べないグリフを GID 直接指定で描ける");

            try (PDDocument doc = new PDDocument()) {
                PDPage page = new PDPage(PDRectangle.A4);
                doc.addPage(page);

                // 埋め込み（サブセット）を伴うフォント。ラベルの日本語描画に使う。
                PDType0Font pdFont = PDType0Font.load(doc, new File(FONT_PATH));

                try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                    // ラベル（showText で描けるのは基底字だけ）
                    label(cs, pdFont, 60, 720, "PDFBox: 左=既定グリフ(GID " + baseGid
                        + ") / 右=IVS異体字(GID " + variantGid + ")");

                    float size = 220f;
                    drawGlyph(cs, ttf, baseGid, unitsPerEm, 90, 430, size);     // 左: 葛の既定字形
                    drawGlyph(cs, ttf, variantGid, unitsPerEm, 330, 430, size); // 右: 葛+VS19 の異体字
                }

                File out = new File("build/pdfbox-glyph.pdf");
                out.getParentFile().mkdirs();
                doc.save(out);
                System.out.println();
                System.out.println("保存: " + out.getAbsolutePath());
                System.out.println("→ format14 から GID を取り、グリフ輪郭を描くことで PDFBox でも IVS 異体字を出せた。");
            }
        }
    }

    private static void label(PDPageContentStream cs, PDType0Font font, float x, float y, String text)
            throws Exception {
        cs.beginText();
        cs.setFont(font, 12);
        cs.newLineAtOffset(x, y);
        cs.showText(text);
        cs.endText();
    }

    /** GID のグリフ輪郭を、(ox,oy) を原点に size ポイント角で塗りつぶし描画する。 */
    private static void drawGlyph(PDPageContentStream cs, TrueTypeFont ttf, int gid,
                                  int unitsPerEm, float ox, float oy, float size) throws Exception {
        GlyphData gd = ttf.getGlyph().getGlyph(gid);
        if (gd == null) {
            System.out.println("(GID " + gid + " は空グリフ)");
            return;
        }
        GeneralPath path = gd.getPath(); // フォント単位・y上向き
        double s = size / (double) unitsPerEm;

        PathIterator it = path.getPathIterator(null);
        float[] c = new float[6];
        double curX = 0, curY = 0;
        while (!it.isDone()) {
            int type = it.currentSegment(c);
            switch (type) {
                case PathIterator.SEG_MOVETO -> {
                    cs.moveTo((float) (ox + c[0] * s), (float) (oy + c[1] * s));
                    curX = c[0]; curY = c[1];
                }
                case PathIterator.SEG_LINETO -> {
                    cs.lineTo((float) (ox + c[0] * s), (float) (oy + c[1] * s));
                    curX = c[0]; curY = c[1];
                }
                case PathIterator.SEG_QUADTO -> {
                    // 2次ベジェを3次ベジェへ変換して curveTo
                    double c1x = curX + 2.0 / 3 * (c[0] - curX);
                    double c1y = curY + 2.0 / 3 * (c[1] - curY);
                    double c2x = c[2] + 2.0 / 3 * (c[0] - c[2]);
                    double c2y = c[3] + 2.0 / 3 * (c[1] - c[3]);
                    cs.curveTo((float) (ox + c1x * s), (float) (oy + c1y * s),
                               (float) (ox + c2x * s), (float) (oy + c2y * s),
                               (float) (ox + c[2] * s), (float) (oy + c[3] * s));
                    curX = c[2]; curY = c[3];
                }
                case PathIterator.SEG_CUBICTO -> {
                    cs.curveTo((float) (ox + c[0] * s), (float) (oy + c[1] * s),
                               (float) (ox + c[2] * s), (float) (oy + c[3] * s),
                               (float) (ox + c[4] * s), (float) (oy + c[5] * s));
                    curX = c[4]; curY = c[5];
                }
                case PathIterator.SEG_CLOSE -> cs.closePath();
                default -> { }
            }
            it.next();
        }
        cs.fill(); // TrueType は非ゼロ回転規則
    }

    // ---- format 14 サブテーブルから (base, selector) の異体字 glyph ID を取り出す ----
    private static int variantGid(byte[] f, int base, int selector) {
        long cmap = tableOffset(f, 0x636D6170); // 'cmap'
        if (cmap < 0) return -1;
        int numTables = u16(f, cmap + 2);
        long f14 = -1;
        for (int i = 0; i < numTables; i++) {
            long enc = cmap + 4 + i * 8L;
            long sub = cmap + u32(f, enc + 4);
            if (u16(f, sub) == 14) { f14 = sub; break; }
        }
        if (f14 < 0) return -1;
        long numRec = u32(f, f14 + 6);
        for (long i = 0; i < numRec; i++) {
            long rec = f14 + 10 + i * 11;
            int varSel = u24(f, rec);
            long nonDefOff = u32(f, rec + 7);
            if (varSel == selector && nonDefOff != 0) {
                long t = f14 + nonDefOff;
                long n = u32(f, t);
                for (long j = 0; j < n; j++) {
                    long m = t + 4 + j * 5;
                    if (u24(f, m) == base) return u16(f, m + 3); // glyphID
                }
            }
        }
        return -1;
    }

    private static long tableOffset(byte[] f, int tag) {
        int numTables = u16(f, 4);
        for (int i = 0; i < numTables; i++) {
            long rec = 12 + i * 16L;
            if (u32(f, rec) == tag) return u32(f, rec + 8);
        }
        return -1;
    }

    private static int u8(byte[] f, long i) { return f[(int) i] & 0xFF; }
    private static int u16(byte[] f, long i) { return (u8(f, i) << 8) | u8(f, i + 1); }
    private static int u24(byte[] f, long i) { return (u8(f, i) << 16) | (u8(f, i + 1) << 8) | u8(f, i + 2); }
    private static long u32(byte[] f, long i) { return ((long) u16(f, i) << 16) | u16(f, i + 2); }
}
