package moji.pdfboxexp;

import java.io.File;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

/**
 * Apache PDFBox で PDF を作り、IVS（異体字セレクタ）・補助面文字が {@code showText} で
 * 扱えるかを実測する実験。
 *
 * <p>予想と要点:
 * <ul>
 *   <li>PDFBox は文字列をコードポイント単位で <b>通常の cmap（format 4/12）</b>で glyph に変換する。
 *       Unicode Variation Sequences 用の <b>format 14 は解釈しない</b>ため、IVS で字形選択はできない。</li>
 *   <li>さらに異体字セレクタ（U+E0100..）自体には通常 cmap のグリフが無いので、
 *       {@code showText("葛+VS")} はそのセレクタで「No glyph」例外になる見込み。</li>
 *   <li>補助面の基底字（𠮷 など）は、フォントがそのコードポイントのグリフを持てば描ける
 *       （サロゲートペアは PDType0Font が処理する）。絵文字は IPAmj明朝にグリフが無く不可の見込み。</li>
 * </ul>
 *
 * 実行: {@code ./gradlew runPdfBox}
 */
public final class PdfBoxIvs {

    private record Test(String label, String text) {}

    public static void main(String[] args) throws Exception {
        String katsuIvs = new StringBuilder().appendCodePoint(0x845B).appendCodePoint(0xE0102).toString();

        Test[] tests = {
            new Test("葛 基底", "葛"),
            new Test("葛+VS19 (IVS)", katsuIvs),
            new Test("異体字セレクタ単体 U+E0102", new String(Character.toChars(0xE0102))),
            new Test("𠮷 補助面(U+20BB7)", "𠮷"),
            new Test("😀 絵文字(U+1F600)", "😀"),
        };

        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            PDType0Font font = PDType0Font.load(doc, new File("C:/Windows/Fonts/ipamjm.ttf"));

            System.out.println("font embedded : IPAmjMincho (ipamjm.ttf)");
            System.out.println("==== showText でエンコードできるか（getStringWidth で事前判定） ====");

            float y = 780;
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                for (Test t : tests) {
                    String result;
                    boolean canRender;
                    try {
                        font.getStringWidth(t.text());   // ここで cmap 変換され、無ければ例外
                        canRender = true;
                        result = "OK（描画可）";
                    } catch (Exception e) {
                        canRender = false;
                        result = "不可: " + e.getClass().getSimpleName() + " — " + e.getMessage();
                    }
                    System.out.printf("  %-26s %s%n", t.label(), result);

                    // 描けるものだけ PDF に描画する（PDF を壊さないため事前判定した）。
                    if (canRender) {
                        cs.beginText();
                        cs.setFont(font, 20);
                        cs.newLineAtOffset(50, y);
                        cs.showText(t.label() + " : " + t.text());
                        cs.endText();
                        y -= 30;
                    }
                }
            }

            File out = new File("build/pdfbox-ivs.pdf");
            out.getParentFile().mkdirs();
            doc.save(out);
            System.out.println();
            System.out.println("保存: " + out.getAbsolutePath());
            System.out.println("→ IVS は format14 を解釈しないため字形選択できず、セレクタは No glyph 例外になる。");
            System.out.println("→ PDFBox で MJ 異体字を出すには glyph ID を自前で選ぶ低レベル処理が要る（showText では不可）。");
        }
    }
}
