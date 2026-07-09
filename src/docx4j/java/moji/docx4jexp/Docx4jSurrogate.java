package moji.docx4jexp;

import java.io.File;

import org.docx4j.TextUtils;
import org.docx4j.openpackaging.packages.WordprocessingMLPackage;
import org.docx4j.openpackaging.parts.WordprocessingML.MainDocumentPart;

/**
 * docx4j（POI とは別系統。JAXB で OOXML をマーシャリングする）で docx にサロゲートペアと
 * IVS（補助面の異体字セレクタ）を書き、読み戻して保持されるかを検証する実験。
 *
 * 実行: {@code ./gradlew runDocx4j}
 */
public final class Docx4jSurrogate {

    public static void main(String[] args) throws Exception {
        // サロゲートペア（𠮷, 😀）＋ IVS（葛+U+E0102 = VS19, 補助面セレクタ）を混在させる。
        String ivs = new StringBuilder().appendCodePoint(0x845B).appendCodePoint(0xE0102).toString();
        String input = "A𠮷B😀C " + ivs;

        File file = new File("build/docx4j-surrogate.docx");
        file.getParentFile().mkdirs();

        WordprocessingMLPackage pkg = WordprocessingMLPackage.createPackage();
        MainDocumentPart main = pkg.getMainDocumentPart();
        main.addParagraphOfText(input);
        pkg.save(file);

        WordprocessingMLPackage loaded = WordprocessingMLPackage.load(file);
        String output = TextUtils.getText(loaded.getMainDocumentPart().getContents());

        System.out.println("library       : docx4j 11.5.14 (JAXB)");
        System.out.println("input         : " + input + "   " + codePoints(input));
        System.out.println("output        : " + output + "   " + codePoints(output));
        System.out.println("完全一致       : " + input.equals(output));
        System.out.println("サロゲート保持 : " + (output.contains("𠮷") && output.contains("😀")));
        System.out.println("IVS保持        : " + output.contains(ivs));
        System.out.println("'?' に化けた   : " + (output.indexOf('?') >= 0));
    }

    private static String codePoints(String s) {
        StringBuilder sb = new StringBuilder("[");
        s.codePoints().forEach(cp -> sb.append(String.format("U+%04X ", cp)));
        return sb.append(']').toString();
    }
}
