package moji.oldpoi;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;

/**
 * 旧 POI(3.16) の XWPF(docx) でサロゲートペアを書いたとき、SXSSF のように '?' へ
 * 化けるのか、それとも保持されるのかを確認する実験。
 *
 * <p>仮説: Bug #61246 は SXSSF(xlsx streaming) 固有なので、docx(XWPF) は 3.16 でも保持される。
 *
 * 実行: {@code ./gradlew runOldPoiDocx}
 */
public final class OldPoiDocxSurrogate {

    public static void main(String[] args) throws Exception {
        String input = "A𠮷B😀C"; // U+20BB7, U+1F600

        File file = new File("build/oldpoi-surrogate.docx");
        file.getParentFile().mkdirs();

        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFParagraph p = doc.createParagraph();
            XWPFRun r = p.createRun();
            r.setText(input);
            try (FileOutputStream out = new FileOutputStream(file)) {
                doc.write(out);
            }
        }

        StringBuilder out = new StringBuilder();
        try (FileInputStream in = new FileInputStream(file);
             XWPFDocument doc = new XWPFDocument(in)) {
            for (XWPFParagraph p : doc.getParagraphs()) {
                for (XWPFRun r : p.getRuns()) {
                    if (r.text() != null) out.append(r.text());
                }
            }
        }
        String output = out.toString();

        System.out.println("POI version   : " + org.apache.poi.Version.getVersion());
        System.out.println("API           : XWPF (docx)");
        System.out.println("input         : " + input + "   " + codePoints(input));
        System.out.println("output        : " + output + "   " + codePoints(output));
        System.out.println("サロゲート保持 : " + input.equals(output));
        System.out.println("'?' に化けた   : " + (output.indexOf('?') >= 0));
    }

    private static String codePoints(String s) {
        StringBuilder sb = new StringBuilder("[");
        s.codePoints().forEach(cp -> sb.append(String.format("U+%04X ", cp)));
        return sb.append(']').toString();
    }
}
