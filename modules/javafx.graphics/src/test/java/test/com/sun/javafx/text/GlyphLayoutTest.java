/*
 * Copyright (c) 2026, Oracle and/or its affiliates. All rights reserved.
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 * This code is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License version 2 only, as
 * published by the Free Software Foundation.  Oracle designates this
 * particular file as subject to the "Classpath" exception as provided
 * by Oracle in the LICENSE file that accompanied this code.
 *
 * This code is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE.  See the GNU General Public License
 * version 2 for more details (a copy is included in the LICENSE file that
 * accompanied this code).
 *
 * You should have received a copy of the GNU General Public License version
 * 2 along with this work; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin St, Fifth Floor, Boston, MA 02110-1301 USA.
 *
 * Please contact Oracle, 500 Oracle Parkway, Redwood Shores, CA 94065 USA
 * or visit www.oracle.com if you need additional information or have any
 * questions.
 */

package test.com.sun.javafx.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.util.ArrayList;
import java.util.List;
import javafx.scene.text.Font;
import org.junit.jupiter.api.Test;
import com.sun.javafx.scene.text.FontHelper;
import com.sun.javafx.scene.text.GlyphList;
import com.sun.javafx.scene.text.TextLayout;
import com.sun.javafx.text.TextRun;
import test.com.sun.javafx.pgstub.StubTextLayout;

public class GlyphLayoutTest {

    @Test
    public void splitsRunsAtAScriptChange() {
        assertEquals(List.of("abc", "中文"), runs("abc中文"));
    }

    @Test
    public void keepsJapaneseInOneRun() {
        assertEquals(List.of("abc", "日本語のテキストです"), runs("abc日本語のテキストです"));
    }

    @Test
    public void keepsHangulAndHanInOneRun() {
        assertEquals(List.of("한국語"), runs("한국語"));
    }

    @Test
    public void splitsRunsAtAScriptChangeOnALaterLayout() {
        String text = "abc中文";
        TextLayout layout = new StubTextLayout();
        layout.setContent(text, FontHelper.getNativeFont(Font.font("System", 10)));
        layout.setAlignment(3);
        layout.setWrapWidth(1000);
        assertEquals(List.of("abc", "中文"), runs(layout, text));
        layout.setWrapWidth(2000);
        assertEquals(List.of("abc", "中文"), runs(layout, text));
    }

    @Test
    public void runAfterAScriptChangeKeepsItsComplexity() {
        assertEquals(List.of("abc", "ก (complex)"), runs("abcก"));
    }

    @Test
    public void keepsAnEmojiSequenceInOneComplexRun() {
        String family = "👨‍👩‍👧";
        assertEquals(List.of("a", family + " (complex)", "b"), runs("a" + family + "b"));
    }

    @Test
    public void keepsFlagsAndKeycapsInOneComplexRunEach() {
        String japan = "🇯🇵";
        String usa = "🇺🇸";
        String one = "1️⃣";
        assertEquals(List.of(japan + " (complex)", usa + " (complex)", one + " (complex)"),
                     runs(japan + usa + one));
    }

    private static List<String> runs(String text) {
        TextLayout layout = new StubTextLayout();
        layout.setContent(text, FontHelper.getNativeFont(Font.font("System", 10)));
        return runs(layout, text);
    }

    private static List<String> runs(TextLayout layout, String text) {
        List<String> runs = new ArrayList<>();
        for (GlyphList glyphs : layout.getRuns()) {
            TextRun run = (TextRun) glyphs;
            String part = text.substring(run.getStart(), run.getEnd());
            runs.add(run.isComplex() ? part + " (complex)" : part);
        }
        return runs;
    }
}
