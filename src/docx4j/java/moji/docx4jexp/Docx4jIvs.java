package moji.docx4jexp;

import java.io.File;
import java.math.BigInteger;
import java.util.List;

import org.docx4j.TextUtils;
import org.docx4j.jaxb.Context;
import org.docx4j.openpackaging.packages.WordprocessingMLPackage;
import org.docx4j.openpackaging.parts.WordprocessingML.MainDocumentPart;
import org.docx4j.wml.Color;
import org.docx4j.wml.HpsMeasure;
import org.docx4j.wml.ObjectFactory;
import org.docx4j.wml.P;
import org.docx4j.wml.R;
import org.docx4j.wml.RFonts;
import org.docx4j.wml.RPr;
import org.docx4j.wml.Text;

/**
 * docx4j で run にフォント（IPAmj明朝 = ファミリ名 "IPAmjMincho"）を明示指定し、
 * IVS/MJ（汎用電子=Moji_Joho）の「正: IVSあり」「誤: IVS除去」を docx に書き出す実験。
 *
 * <p>docx4j は POI の XWPFRun.setFontFamily に相当する近道が無く、{@code w:rPr/w:rFonts} を
 * 手で組み立てる。東アジア文字には {@code w:eastAsia} を設定するのが要点。
 *
 * 実行: {@code ./gradlew runDocx4jIvs}
 */
public final class Docx4jIvs {

    private static final String FONT = "IPAmjMincho";
    private static final ObjectFactory F = Context.getWmlObjectFactory();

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

    public static void main(String[] args) throws Exception {
        File file = new File("build/docx4j-ivs.docx");
        file.getParentFile().mkdirs();

        WordprocessingMLPackage pkg = WordprocessingMLPackage.createPackage();
        MainDocumentPart main = pkg.getMainDocumentPart();

        main.getContent().add(para(
            run("docx4j / IVS(MJ=Moji_Joho)  正=IVSあり / 誤=IVS除去", false, false)));

        for (Sample s : SAMPLES) {
            main.getContent().add(para(
                run(s.label() + "  正:", false, false),
                run(s.withIvs(), true, false),        // 正: IVSあり（IPAmjMincho）
                run("  誤:", false, false),
                run(s.baseOnly(), true, true),         // 誤: IVS除去（赤・IPAmjMincho）
                run("  " + codePoints(s.withIvs()), false, false)));
        }

        pkg.save(file);
        System.out.println("書き込み完了: " + file.getAbsolutePath());
        System.out.println("  run に w:rFonts(eastAsia/hAnsi/ascii)=\"" + FONT + "\" を指定した。");

        verify(file);
    }

    /** テキストとフォント/色を持つ run を作る。 */
    private static R run(String text, boolean withFont, boolean red) {
        R r = F.createR();
        Text t = F.createText();
        t.setValue(text);
        t.setSpace("preserve");
        r.getContent().add(F.createRT(t));

        RPr rpr = F.createRPr();
        HpsMeasure sz = F.createHpsMeasure();
        sz.setVal(BigInteger.valueOf(32)); // 16pt（半ポイント単位）
        rpr.setSz(sz);
        rpr.setSzCs(sz);
        if (withFont) {
            RFonts rf = F.createRFonts();
            rf.setAscii(FONT);
            rf.setHAnsi(FONT);
            rf.setEastAsia(FONT);
            rpr.setRFonts(rf);
        }
        if (red) {
            Color c = F.createColor();
            c.setVal("FF0000");
            rpr.setColor(c);
        }
        r.setRPr(rpr);
        return r;
    }

    private static P para(R... runs) {
        P p = F.createP();
        for (R r : runs) p.getContent().add(r);
        return p;
    }

    private static void verify(File file) throws Exception {
        WordprocessingMLPackage loaded = WordprocessingMLPackage.load(file);
        String all = TextUtils.getText(loaded.getMainDocumentPart().getContents());
        System.out.println();
        System.out.println("==== 読み戻し検証 ====");
        int ok = 0, ng = 0;
        for (Sample s : SAMPLES) {
            boolean present = all.contains(s.withIvs());
            if (present) ok++; else ng++;
            System.out.printf("  %-8s 正[%s] 保持=%b%n", s.label(), codePoints(s.withIvs()), present);
        }
        System.out.printf("結果: 保持 %d / 欠落 %d,  '?'化け=%b%n", ok, ng, all.indexOf('?') >= 0);
        System.out.println("→ フォント指定は document.xml の w:rFonts に埋め込まれる（下でバイト確認可）。");
    }

    private static String codePoints(String s) {
        StringBuilder sb = new StringBuilder("[");
        s.codePoints().forEach(cp -> sb.append(String.format("U+%04X ", cp)));
        return sb.append(']').toString();
    }
}
