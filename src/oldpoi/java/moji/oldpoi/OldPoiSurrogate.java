package moji.oldpoi;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * 旧 POI(3.16) の SXSSF（ストリーミング書き込み）でサロゲートペアを書くと
 * '?' に化ける既知バグ(Bug #61246, POI 3.17 で修正)を再現する実験。
 *
 * <p>このクラスは POI 3.16 のみをクラスパスに載せて実行する（build.gradle の runOldPoi）。
 * 実行: {@code ./gradlew runOldPoi}
 */
public final class OldPoiSurrogate {

    public static void main(String[] args) throws Exception {
        String input = "A𠮷B😀C"; // U+20BB7, U+1F600 のサロゲートペアを含む

        File file = new File("build/oldpoi-surrogate.xlsx");
        file.getParentFile().mkdirs();

        // SXSSF（ストリーミング）で書き込む ← ここに旧版のバグがある。
        try (SXSSFWorkbook wb = new SXSSFWorkbook()) {
            Sheet sheet = wb.createSheet("s");
            sheet.createRow(0).createCell(0).setCellValue(input);
            try (FileOutputStream out = new FileOutputStream(file)) {
                wb.write(out);
            }
            wb.dispose();
        }

        // 読み戻して、書いた文字列がどうなったか確認する。
        String output;
        try (FileInputStream in = new FileInputStream(file);
             XSSFWorkbook wb = new XSSFWorkbook(in)) {
            output = wb.getSheetAt(0).getRow(0).getCell(0).getStringCellValue();
        }

        System.out.println("POI version   : " + org.apache.poi.Version.getVersion());
        System.out.println("API           : SXSSF (streaming)");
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
