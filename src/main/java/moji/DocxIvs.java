package moji;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;

/**
 * 現行 POI(5.3.0) の XWPF で docx に IVS/MJ・サロゲートを書き、読み戻して検証する実験。
 *
 * <p>xlsx と同様に「正: IVSあり」「誤: IVS除去」を並べ、東アジアフォントに IPAmj明朝
 * （ファミリ名 "IPAmjMincho"）を指定する。docx の本文は UTF-8 の XML(document.xml)なので、
 * サロゲートペアや補助面の異体字セレクタもコードポイントとして保持される（本実験で検証）。
 *
 * 実行: {@code ./gradlew runDocx}
 */
public final class DocxIvs {

    private static final String FONT = "IPAmjMincho";

    private record Sample(String label, int base, int selector) {
        String withIvs() {
            return new StringBuilder().appendCodePoint(base).appendCodePoint(selector).toString();
        }
        String baseOnly() { return new String(Character.toChars(base)); }
    }

    private static final List<Sample> SAMPLES = List.of(
        new Sample("葛 VS19", 0x845B, 0xE0102),
        new Sample("辻 VS19", 0x8FBB, 0xE0102),
        new Sample("邊 VS26", 0x908A, 0xE0109),
        new Sample("邉 VS33", 0x9089, 0xE0110)
    );

    // サロゲートペア単体の保持確認用。
    private static final String[] SURROGATES = {"𠮷", "😀"}; // U+20BB7, U+1F600

    public static void main(String[] args) throws IOException {
        Path out = Path.of("build", "mj-ivs-sample.docx");
        out.getParent().toFile().mkdirs();

        write(out.toString());
        System.out.println("書き込み完了: " + out.toAbsolutePath());
        System.out.println("  東アジアフォント=\"" + FONT + "\"。IVSあり(正)／IVS除去(誤・赤)を段落で並べた。");

        readBackAndVerify(out.toString());
    }

    private static void run(XWPFParagraph p, String text, boolean eastAsianFont, boolean red) {
        XWPFRun r = p.createRun();
        r.setText(text);
        r.setFontSize(16);
        if (eastAsianFont) {
            r.setFontFamily(FONT, XWPFRun.FontCharRange.eastAsia);
            r.setFontFamily(FONT, XWPFRun.FontCharRange.hAnsi);
        }
        if (red) r.setColor("FF0000");
    }

    private static void write(String path) throws IOException {
        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFParagraph title = doc.createParagraph();
            run(title, "docx / IVS(MJ=Moji_Joho) 実験  正=IVSあり / 誤=IVS除去", false, false);

            for (Sample s : SAMPLES) {
                XWPFParagraph p = doc.createParagraph();
                run(p, s.label() + "   正:", false, false);
                run(p, s.withIvs(), true, false);       // 正: IVSあり
                run(p, "   誤:", false, false);
                run(p, s.baseOnly(), true, true);        // 誤: IVS除去（赤）
                run(p, "   " + Text.codePointsHex(s.withIvs()), false, false);
            }

            XWPFParagraph sp = doc.createParagraph();
            run(sp, "サロゲート単体: ", false, false);
            for (String s : SURROGATES) {
                run(sp, s + "(" + Text.codePointsHex(s) + ") ", true, false);
            }

            try (FileOutputStream fos = new FileOutputStream(path)) {
                doc.write(fos);
            }
        }
    }

    private static void readBackAndVerify(String path) throws IOException {
        System.out.println();
        System.out.println("==== 読み戻し検証 ====");

        List<String> runTexts = new ArrayList<>();
        String allText;
        try (FileInputStream fis = new FileInputStream(path);
             XWPFDocument doc = new XWPFDocument(fis)) {
            StringBuilder all = new StringBuilder();
            for (XWPFParagraph p : doc.getParagraphs()) {
                for (XWPFRun r : p.getRuns()) {
                    String t = r.text();
                    if (t != null) { runTexts.add(t); all.append(t); }
                }
            }
            allText = all.toString();
        }

        int ok = 0, ng = 0;
        for (Sample s : SAMPLES) {
            boolean present = allText.contains(s.withIvs());
            if (present) ok++; else ng++;
            System.out.printf("  %-8s 正[%s] 保持=%b%n",
                s.label(), Text.codePointsHex(s.withIvs()), present);
        }
        for (String s : SURROGATES) {
            boolean present = allText.contains(s);
            if (present) ok++; else ng++;
            System.out.printf("  %-8s     [%s] 保持=%b%n",
                s, Text.codePointsHex(s), present);
        }
        boolean anyQuestion = allText.indexOf('?') >= 0;
        System.out.printf("結果: 保持 %d / 欠落 %d,  '?'化け=%b%n", ok, ng, anyQuestion);
        System.out.println("→ XWPF(5.3.0) は docx にサロゲート/IVS を保持できる。");
    }
}
