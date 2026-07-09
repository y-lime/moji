package moji;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * Apache POI で xlsx に IVS（異体字セレクタ）を書き、読み戻して検証する実験。
 *
 * <p>シートは「正／誤」を隣り合わせて字形差を見せる構成:
 * <ul>
 *   <li><b>正: IVSあり</b>  … 基底＋U+E0100.. をそのまま格納。対応フォントなら異体字グリフが出る。</li>
 *   <li><b>誤: IVS除去</b>  … 同じ文字から異体字セレクタを外した基底のみ。必ず基底グリフ＝“間違った字形”
 *       になる。フォント環境に依らず再現するので、正列との違いが一目で分かる。</li>
 * </ul>
 * この環境の実測（{@code ./gradlew runFontIvs}）では Yu Mincho が最も IVS 対応が広いので正列の基準に使う。
 *
 * 実行: {@code ./gradlew runExcel}
 */
public final class ExcelIvs {

    /**
     * 正列（IVSあり）の基準フォント。MJ文字（汎用電子/Moji_Joho コレクション）の全字形を持つ。
     * 注意: Excel が照合するファミリ名は「IPAmj明朝」ではなく "IPAmjMincho"。
     */
    private static final String PRIMARY = "IPAmjMincho";
    /**
     * 参考フォント。いずれも Adobe-Japan1 系で、下のサンプルが使う Moji_Joho の IVS には
     * 対応しないため基底字形になる ＝「同じ IVS でもコレクションが違えば描けない」ことの観察用。
     */
    private static final String[] REFERENCE = {"Yu Mincho", "BIZ UDMincho"};

    /**
     * @param base     基底漢字のコードポイント
     * @param selector 異体字セレクタ（U+E0100..）。IPAmj明朝の Moji_Joho 実装が持つものを選ぶ。
     */
    private record Sample(String label, int base, int selector) {
        String withIvs() {
            return new StringBuilder().appendCodePoint(base).appendCodePoint(selector).toString();
        }
        String baseOnly() {
            return new String(Character.toChars(base));
        }
    }

    // runFontIvs で IPAmj明朝(Moji_Joho) の nonDefaultUVS に入っていることを確認済みの組。
    // 同じ字でも Yu Mincho(Adobe-Japan1) が使う VS17/VS18 とは別のセレクタである点に注意。
    private static final List<Sample> SAMPLES = List.of(
        new Sample("葛 VS19", 0x845B, 0xE0102),
        new Sample("辻 VS19", 0x8FBB, 0xE0102),
        new Sample("芦 VS19", 0x82A6, 0xE0102),
        new Sample("邊 VS26", 0x908A, 0xE0109),
        new Sample("邉 VS33", 0x9089, 0xE0110)
    );

    public static void main(String[] args) throws IOException {
        Path out = Path.of("build", "mj-ivs-sample.xlsx");
        out.getParent().toFile().mkdirs();

        write(out.toString());
        System.out.println("書き込み完了: " + out.toAbsolutePath());
        System.out.println("  『正: IVSあり(" + PRIMARY + ")』と『誤: IVS除去(" + PRIMARY
            + ")』を隣接。Excel で開くと同フォント内で字形が変わるのが見える。");

        readBackAndVerify(out.toString());
    }

    private static XSSFCellStyle textStyle(XSSFWorkbook wb, String fontName, boolean red) {
        XSSFFont f = wb.createFont();
        f.setFontName(fontName);
        f.setFontHeightInPoints((short) 20);
        if (red) f.setColor(IndexedColors.RED.getIndex());
        XSSFCellStyle st = wb.createCellStyle();
        st.setFont(f);
        return st;
    }

    private static void write(String path) throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet("ivs-correct-vs-wrong");

            XSSFCellStyle correct = textStyle(wb, PRIMARY, false);
            XSSFCellStyle wrong = textStyle(wb, PRIMARY, true);    // 誤列は赤字で強調
            XSSFCellStyle[] refStyles = new XSSFCellStyle[REFERENCE.length];
            for (int i = 0; i < REFERENCE.length; i++) refStyles[i] = textStyle(wb, REFERENCE[i], false);

            // 列: 0 ラベル / 1 正(IVSあり) / 2 誤(IVS除去) / 3.. 参考フォント / 末尾 コードポイント
            String[] headers = new String[4 + REFERENCE.length];
            headers[0] = "ラベル";
            headers[1] = "正: IVSあり (" + PRIMARY + ")";
            headers[2] = "誤: IVS除去 (" + PRIMARY + ")";
            for (int i = 0; i < REFERENCE.length; i++) headers[3 + i] = "参考: " + REFERENCE[i];
            int cpCol = 3 + REFERENCE.length;
            headers[cpCol] = "コードポイント(IVSあり)";

            XSSFRow header = sheet.createRow(0);
            for (int c = 0; c < headers.length; c++) header.createCell(c).setCellValue(headers[c]);

            int r = 1;
            for (Sample s : SAMPLES) {
                XSSFRow row = sheet.createRow(r++);
                row.createCell(0).setCellValue(s.label());

                XSSFCell ok = row.createCell(1);
                ok.setCellValue(s.withIvs());      // 正: IVSあり
                ok.setCellStyle(correct);

                XSSFCell ng = row.createCell(2);
                ng.setCellValue(s.baseOnly());     // 誤: IVSを外した基底のみ
                ng.setCellStyle(wrong);

                for (int i = 0; i < REFERENCE.length; i++) {
                    XSSFCell ref = row.createCell(3 + i);
                    ref.setCellValue(s.withIvs()); // 参考フォントでの IVSあり
                    ref.setCellStyle(refStyles[i]);
                }

                row.createCell(cpCol).setCellValue(Text.codePointsHex(s.withIvs()));
            }

            for (int c = 0; c < headers.length; c++) sheet.setColumnWidth(c, 22 * 256);

            try (FileOutputStream fos = new FileOutputStream(path)) {
                wb.write(fos);
            }
        }
    }

    /** 書いた xlsx を開き直し、正列（IVSあり）のコードポイントが往復で保持されるか確認する。 */
    private static void readBackAndVerify(String path) throws IOException {
        System.out.println();
        System.out.println("==== 読み戻し検証（正列: IVSあり） ====");
        int ok = 0, ng = 0;
        try (FileInputStream fis = new FileInputStream(path);
             XSSFWorkbook wb = new XSSFWorkbook(fis)) {
            XSSFSheet sheet = wb.getSheetAt(0);
            for (int r = 1; r <= SAMPLES.size(); r++) {
                Row row = sheet.getRow(r);
                Sample expected = SAMPLES.get(r - 1);
                String correct = row.getCell(1).getStringCellValue();
                String stripped = row.getCell(2).getStringCellValue();
                boolean match = expected.withIvs().equals(correct);
                if (match) ok++; else ng++;
                System.out.printf("  %-8s 正[%s]  誤[%s]  往復一致=%b%n",
                    expected.label(),
                    Text.codePointsHex(correct),
                    Text.codePointsHex(stripped),
                    match);
            }
        }
        System.out.printf("結果: 一致 %d / 不一致 %d%n", ok, ng);
        System.out.println("→ 正列は IVS(U+E010x) を保持、誤列は基底のみ。Excel で字形の差を目視できる。");
    }
}
