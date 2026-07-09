# moji — Java 文字実験プロジェクト

Java で「文字」に関する挙動を確かめるための実験プロジェクト。
Java 21 / Gradle 9 で、コードポイント・文字コード変換・Unicode 正規化・全角半角/文字判定、
そして **IVS（異体字セレクタ）** と **MJ文字（文字情報基盤）** を扱う。

## 実行

```bash
./gradlew run     # 全デモを実行（標準出力に結果を表示）
./gradlew test    # 挙動を固定した JUnit テスト
```

> Windows でも UTF-8 で出力するよう JVM 引数を設定済み（`build.gradle` の `applicationDefaultJvmArgs`）。

## 実験テーマ（`src/main/java/moji/`）

| クラス | 内容 |
| --- | --- |
| `CodePoints` | `char`(UTF-16 コードユニット) と コードポイントの違い。サロゲートペア・絵文字 ZWJ 連結。 |
| `Encodings` | UTF-8 / UTF-16 / Shift_JIS / MS932 / EUC-JP のバイト列比較、変換不可文字の検出。 |
| `Normalization` | NFC/NFD/NFKC/NFKD。結合濁点・互換文字・全角の畳み込み。 |
| `WidthAndType` | 全角↔半角（NFKC）、`Character.getType` / `isIdeographic` などの文字種判定。 |
| `Ivs` | 異体字セレクタ（VS1–VS256）の判定・番号付け、基底＋VS の単位分解、`stripSelectors`。 |
| `Mj` | MJ文字図形名 と IVS の相互引き（サンプル表）。本物の一覧表 CSV を読む口も記載。 |

## IVS / MJ についてのメモ

- **異体字セレクタ**は2ブロック: `U+FE00–FE0F`(VS1–16) と `U+E0100–E01EF`(VS17–256)。
  漢字の字形選択（IVD/IVS）に使うのは後者。IVS ＝「基底の漢字1つ ＋ VS17–256 の1つ」。
- 同じ Unicode 基底文字でも IVS が違えば別字形。`String.equals` は別物と判定するが、
  `Ivs.stripSelectors` で基底のみにすれば同一視できる（検索・キー化に有用）。
- **MJ文字**（文字情報基盤）は各字形に MJ文字図形名（例 `MJ026060`）を割り当て、
  「実装したUCS ＋ Moji_Joho IVS」で表現する。実データは IPA『MJ文字情報一覧表』CSV から
  `Mj.MjRecord` を組み立てて使う（`Mj.java` のコメント参照）。IVD 対応フォント（IPAmj明朝など）
  でないと字形差は画面上では見えない点に注意。

## 環境

- JDK 21（`java.toolchain` で固定）
- Gradle 9.2.1（wrapper 同梱）
