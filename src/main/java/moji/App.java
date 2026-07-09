package moji;

/**
 * 文字に関する実験のエントリポイント。各テーマのデモを順に実行する。
 * 実行: {@code gradle run}
 */
public final class App {
    public static void main(String[] args) {
        System.out.println("moji — Java 文字実験プロジェクト");
        System.out.println("実行環境の既定文字コード: " + java.nio.charset.Charset.defaultCharset());

        CodePoints.run();
        Encodings.run();
        Normalization.run();
        WidthAndType.run();
        Ivs.run();
        Mj.run();
    }
}
