# moji — Java 文字実験プロジェクト

Java で「文字」に関する挙動を確かめるための実験プロジェクト。
Java 21 / Gradle 9 で、コードポイント・文字コード変換・Unicode 正規化・全角半角/文字判定、
そして **IVS（異体字セレクタ）** と **MJ文字（文字情報基盤）** を扱う。

## 実行

```bash
./gradlew run        # 全デモを実行（標準出力に結果を表示）
./gradlew test       # 挙動を固定した JUnit テスト
./gradlew runExcel   # Apache POI で MJ+文字/IVS を xlsx に書き出し、読み戻して検証
./gradlew runFontIvs # インストール済みフォントの IVS(cmap format14) 対応を実測
./gradlew runNewPoi  # 現行POI 5.3.0 の SXSSF でサロゲート保持を確認
./gradlew runOldPoi  # 旧POI 3.16 の SXSSF でサロゲートが '?' に化けるのを再現
./gradlew runOldPoiXssf # 旧POI 3.16 の XSSF(非ストリーミング) でも化けるのを確認
./gradlew runDocx      # 現行POI 5.3.0 の XWPF で docx に MJ/IVS・サロゲートを書き検証
./gradlew runOldPoiDocx # 旧POI 3.16 の XWPF(docx) でサロゲートが '?' に化けるのを再現
./gradlew runDocx4j     # docx4j(JAXB系) で docx にサロゲート/IVS を書き完全一致を確認
./gradlew runDocx4jIvs  # docx4j で IPAmj明朝を指定し IVS/MJ の正・誤を docx 出力
./gradlew runPdfBox     # PDFBox で IPAmj明朝を埋め込み IVS/補助面の showText 可否を実測
./gradlew runPdfBoxGlyph # PDFBox で format14 の GID を取り IVS異体字の輪郭を描いて PDF 出力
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
| `ExcelIvs` | Apache POI で xlsx に MJ+文字/IVS を書き→読み戻し検証。複数フォント列で字形差を観察。 |

## Excel（Apache POI）で MJ+文字 / IVS は扱えるか

`./gradlew runExcel` で `build/mj-ivs-sample.xlsx` を生成する。分けて考える:

1. **データ保持**: xlsx は共有文字列を UTF-8 の XML で持つため、サロゲートペアや IVS
   （基底＋`U+E0100`..）は**コードポイントとして壊れず往復できる**（本実験で往復一致を確認済み。
   `sharedStrings.xml` 内で `U+E0102` が UTF-8 4バイト `F3 A0 84 82` として格納されるのを確認）。
   → 「POI で MJ+/IVS 文字を書けるか？」は **YES**（正しく格納・読み出しできる）。
   - **バージョン注意（実験で再現済み）**: 旧 POI（3.17 未満）の **SXSSF は書き込み時にサロゲート文字を
     `?` に置換する**不具合があった（Bug #61246、POI 3.17 / 2017-09-15 で修正）。
     `./gradlew runOldPoi`(3.16) と `./gradlew runNewPoi`(5.3.0) で同じ入力 `A𠮷B😀C` を比較すると:

     入力 `A𠮷B😀C`（U+20BB7, U+1F600 を含む）を書いた結果:

     | 形式 / API | POI 3.16 | POI 5.3.0 |
     |---|---|---|
     | xlsx / XSSF（非ストリーミング） | `A??B??C`（保持false） | `A𠮷B😀C`（保持true） |
     | xlsx / SXSSF（ストリーミング）  | `A??B??C`（保持false） | `A𠮷B😀C`（保持true） |
     | docx / XWPF                    | `A??B??C`（保持false） | `A𠮷B😀C`（保持true） |

     旧版は文字列を `char`(UTF-16 コードユニット)単位で処理し、上位/下位サロゲートを別々に `?` へ
     置換していた（1文字の 𠮷=char2個 → `??`）。**当初「SXSSF 固有」と見立てたが、実験で否定**。
     3.16 は **XSSF/SXSSF/XWPF いずれでも**化ける＝ Bug タイトルは SXSSF だが実害は 3.16 全体に及ぶ。
     5.3.0 は全経路で保持（xlsx は `sharedStrings.xml` の `F3 A0 84 82` でバイト確認、docx は往復一致）。
     3.16 は独立ソースセット `src/oldpoi/`＋専用クラスパスに隔離して 5.3.0 と衝突させずに実行している。

### docx4j（POI とは別系統）での比較

`./gradlew runDocx4j`。docx4j 11.5.14 は JAXB で OOXML をマーシャリングする別実装。
サロゲート（𠮷/😀）＋ IVS（葛+U+E0102）混在の入力を書いて読み戻すと **完全一致（`?`化けなし）**。

| ライブラリ / API | サロゲート | IVS |
|---|---|---|
| POI 3.16（XSSF/SXSSF/XWPF） | ❌ `?` 化け | ❌ |
| POI 5.3.0（XSSF/SXSSF/XWPF） | ✅ | ✅ |
| docx4j 11.5.14（JAXB） | ✅ | ✅（完全一致） |

→ 補助面文字を潰すのは旧 POI 特有の実装問題。docx4j は独立ソースセット `src/docx4j/` に隔離。

### PDFBox（PDF生成）は IVS を描けない — 描画系の限界

`./gradlew runPdfBox`。PDF は Word/Excel と違い、**ライブラリ自身がグリフを選んで埋め込む**。
PDFBox の下層 FontBox は起動時に `Format 14 cmap table is not supported and will be ignored` と
警告し、**IVS(format 14) を解釈しない**。IPAmj明朝を埋め込んで `showText` した実測:

| 入力 | 結果 |
|---|---|
| 葛（基底） | ✅ 描画可（通常 cmap のグリフ） |
| 葛+VS19（IVS） | ❌ `No glyph for U+E0102`（異体字セレクタに通常グリフが無く例外） |
| 𠮷（補助面 U+20BB7） | ✅ 描画可（サロゲートペアは PDType0Font が処理） |
| 😀（絵文字 U+1F600） | ❌ No glyph（IPAmj明朝に絵文字グリフ無し） |

→ **決定的な違い**: POI/docx4j は「テキスト＋フォント名」を保存し描画は Word/Excel に委譲するので
IVS が効く。PDFBox は自前描画かつ format 14 非対応なので、**標準 API では MJ 異体字を出せない**
（glyph ID を自分で選ぶ低レベル処理が必要）。補助面の基底字は PDFBox でも問題なし。
PDFBox は独立ソースセット `src/pdfbox/` に隔離。

#### 「フォント埋め込み」と GID 直接描画による回避（`runPdfBoxGlyph`）

- `PDType0Font.load` は既定で**使用グリフのサブセットを自動で埋め込む**。つまり埋め込みは済んでおり、
  IVS が出ない原因は埋め込み不足ではなく**グリフ選択**（`showText` が通常 cmap で引く）にある。
- 回避策: **format 14 テーブルから異体字の glyph ID を自前で取得**し、FontBox の `GlyphData#getPath()`
  で得たグリフ輪郭を PDF にベクター描画する。実測では 葛(U+845B) の既定 GID=23478 に対し、
  葛+VS19 の異体字 GID=23477 を取得でき、両字形を PDF に描き分けられた（`build/pdfbox-glyph.pdf`）。
- 教訓: PDFBox でも MJ 異体字は出せるが、`showText` ではなく **GID を自分で解決して描く**必要がある。

`./gradlew runDocx4jIvs` は run にフォントを明示指定する版。docx4j には `XWPFRun.setFontFamily` の
ような近道が無いので `w:rPr/w:rFonts`（`ascii`/`hAnsi`/`eastAsia`）を手で組み立てる。生成した
`build/docx4j-ivs.docx` の `document.xml` には `w:rFonts w:eastAsia="IPAmjMincho"` が正/誤の各 run に
埋め込まれ（8箇所）、IVS も UTF-8 4バイトのまま保持される。Word で開くと POI 版と同様に
「正: IVSあり（異体字）」と「誤: IVS除去（基底）」の字形差が IPAmj明朝 で見える。
2. **字形の表示**: 異体字の“見た目”は、セルフォントに IVD 対応フォントが指定され、かつ閲覧環境に
   そのフォントが入っているかに依存。POI 側はフォント名の指定まで（描画は Excel/フォント任せ）。
   シートは「正: IVSあり」「誤: IVS除去（基底のみ）」を隣接させ、字形差を目視できるようにしている。
3. **IVS が効かない時は □ ではなく基底字だけになる**。異体字セレクタは Unicode の
   *Default_Ignorable_Code_Point* なので、フォントが未対応なら描画側がセレクタを**黙って捨て**、
   基底グリフだけを表示する。□（豆腐）が出るのは「基底のグリフ自体がどのフォントにも無い」別現象。
4. **コレクション依存（重要）**: 同じ基底字でも、フォントが実装する IVD コレクションによって
   使う異体字セレクタが違う。この環境の実測（`./gradlew runFontIvs`）:
   - 葛(U+845B): **Yu Mincho(Adobe-Japan1)=VS17** / **IPAmj明朝(汎用電子/Moji_Joho)=VS19,21–25**
   - つまり **MJ文字＝Moji_Joho の IVS** を使わないと IPAmj明朝でも異体字は出ない。逆に Moji_Joho
     の IVS を Adobe-Japan1 系フォント(Yu Mincho 等)に渡しても基底字形になる。
   - 参考: Excel が照合するファミリ名は「IPAmj明朝」ではなく **`IPAmjMincho`**（`runFontIvs` の name より）。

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
