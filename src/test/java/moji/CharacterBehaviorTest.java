package moji;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.text.Normalizer;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** 実験で確かめた Java の文字挙動を、実行可能な仕様として固定するテスト。 */
class CharacterBehaviorTest {

    @Nested
    @DisplayName("コードポイント / サロゲート")
    class CodePointTest {
        @Test
        void surrogatePairCountsAsTwoCharsButOneCodePoint() {
            String s = "𠮷"; // U+20BB7
            assertEquals(2, s.length());
            assertEquals(1, s.codePointCount(0, s.length()));
            assertFalse(Character.isBmpCodePoint(s.codePointAt(0)));
        }
    }

    @Nested
    @DisplayName("Unicode 正規化")
    class NormalizationTest {
        @Test
        void composedAndDecomposedAreEqualOnlyAfterNfc() {
            String composed = "が";        // が
            String decomposed = "が"; // か + 濁点
            assertNotEquals(composed, decomposed);
            assertEquals(
                Normalizer.normalize(composed, Normalizer.Form.NFC),
                Normalizer.normalize(decomposed, Normalizer.Form.NFC));
        }

        @Test
        void nfkcFoldsCompatibilityCharacters() {
            assertEquals("ABC123", Normalizer.normalize("ＡＢＣ１２３", Normalizer.Form.NFKC));
            assertEquals("株式会社", Normalizer.normalize("㍿", Normalizer.Form.NFKC));
        }
    }

    @Nested
    @DisplayName("IVS / 異体字セレクタ")
    class IvsTest {
        @Test
        void ivsSameBaseDifferentSelector() {
            String a = "葛󠄀"; // 葛 + U+E0100
            String b = "葛󠄁"; // 葛 + U+E0101
            assertNotEquals(a, b);
            assertEquals(Ivs.stripSelectors(a), Ivs.stripSelectors(b));
        }

        @Test
        void variationSelectorNumbering() {
            assertEquals(16, Ivs.variationSelectorNumber(0xFE0F)); // VS16
            assertEquals(17, Ivs.variationSelectorNumber(0xE0100)); // VS17
            assertEquals(256, Ivs.variationSelectorNumber(0xE01EF)); // VS256
            assertEquals(-1, Ivs.variationSelectorNumber('あ'));
        }

        @Test
        void splitSeparatesBaseAndSelector() {
            List<Ivs.Unit> units = Ivs.split("山葛󠄁田");
            assertEquals(3, units.size());
            assertFalse(units.get(0).hasSelector());
            assertTrue(units.get(1).hasSelector());
            assertEquals(0xE0101, units.get(1).selector());
        }
    }
}
