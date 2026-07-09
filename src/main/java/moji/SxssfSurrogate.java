package moji;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * 対比用: 現行 POI(5.3.0) の SXSSF で {@link moji.oldpoi.OldPoiSurrogate} と同じ入力を書き、
 * サロゲートペアが保持される（'?' に化けない）ことを確認する。
 *
 * 実行: {@code ./gradlew runNewPoi}
 */
public final class SxssfSurrogate {

    public static void main(String[] args) throws Exception {
        String input = "A𠮷B😀C"; // U+20BB7, U+1F600

        File file = new File("build/newpoi-surrogate.xlsx");
        file.getParentFile().mkdirs();

        try (SXSSFWorkbook wb = new SXSSFWorkbook()) {
            Sheet sheet = wb.createSheet("s");
            sheet.createRow(0).createCell(0).setCellValue(input);
            try (FileOutputStream out = new FileOutputStream(file)) {
                wb.write(out);
            }
            wb.dispose();
        }

        String output;
        try (FileInputStream in = new FileInputStream(file);
             XSSFWorkbook wb = new XSSFWorkbook(in)) {
            output = wb.getSheetAt(0).getRow(0).getCell(0).getStringCellValue();
        }

        System.out.println("POI version   : " + org.apache.poi.Version.getVersion());
        System.out.println("API           : SXSSF (streaming)");
        System.out.println("input         : " + input + "   " + Text.codePointsHex(input));
        System.out.println("output        : " + output + "   " + Text.codePointsHex(output));
        System.out.println("サロゲート保持 : " + input.equals(output));
        System.out.println("'?' に化けた   : " + (output.indexOf('?') >= 0));
    }
}
