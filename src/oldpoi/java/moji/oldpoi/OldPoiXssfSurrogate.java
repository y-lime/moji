package moji.oldpoi;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * 旧 POI(3.16) の XSSF（非ストリーミング xlsx）でサロゲートペアが保持されるか、それとも
 * SXSSF/XWPF と同様に '?' へ化けるかを確認する実験。
 *
 * <p>Bug #61246 のタイトルは "SXSSF" 限定を示唆する。非ストリーミングの XSSF が保持するなら、
 * 化けるのは特定 API のみと分かる。逆に化けるなら 3.16 全体の問題と分かる。
 *
 * 実行: {@code ./gradlew runOldPoiXssf}
 */
public final class OldPoiXssfSurrogate {

    public static void main(String[] args) throws Exception {
        String input = "A𠮷B😀C"; // U+20BB7, U+1F600

        File file = new File("build/oldpoi-surrogate-xssf.xlsx");
        file.getParentFile().mkdirs();

        // XSSF（非ストリーミング）で書き込む。
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("s");
            sheet.createRow(0).createCell(0).setCellValue(input);
            try (FileOutputStream out = new FileOutputStream(file)) {
                wb.write(out);
            }
        }

        String output;
        try (FileInputStream in = new FileInputStream(file);
             XSSFWorkbook wb = new XSSFWorkbook(in)) {
            output = wb.getSheetAt(0).getRow(0).getCell(0).getStringCellValue();
        }

        System.out.println("POI version   : " + org.apache.poi.Version.getVersion());
        System.out.println("API           : XSSF (非ストリーミング xlsx)");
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
