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

package test.com.sun.javafx.font;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.sun.javafx.font.AndroidFontFinderShim;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class AndroidFontFinderTest {

    private static final String FONTS_XML = """
            <?xml version="1.0" encoding="utf-8"?>
            <familyset version="23">
                <family name="sans-serif">
                    <font weight="400" style="normal">Roboto-Regular.ttf
                        <axis tag="wght" stylevalue="400" />
                    </font>
                    <font weight="400" style="italic">Roboto-Italic.ttf</font>
                </family>
                <alias name="sans-serif-medium" to="sans-serif" weight="500" />
                <family name="serif">
                    <font weight="400" style="normal">NotoSerif-Regular.ttf</font>
                </family>
                <family lang="und-Arab" variant="elegant">
                    <font weight="400" style="normal">NotoNaskhArabic-Regular.ttf</font>
                    <font weight="700" style="normal">NotoNaskhArabic-Bold.ttf</font>
                </family>
                <family lang="und-Thai">
                    <font weight="400" style="normal">NotoSansThai-Regular.ttf</font>
                </family>
                <family lang="zh-Hans">
                    <font weight="400" style="normal" index="2">NotoSansCJK-Regular.ttc</font>
                    <font weight="400" style="normal" index="2" fallbackFor="serif">NotoSerifCJK-Regular.ttc</font>
                </family>
                <family lang="ja">
                    <font weight="400" style="normal" index="0">NotoSansCJK-Regular.ttc</font>
                </family>
                <family lang="und-Zsye">
                    <font weight="400" style="normal">NotoColorEmoji.ttf</font>
                </family>
            </familyset>
            """;

    @TempDir
    private Path fontsDir;

    @BeforeEach
    public void createFontFiles() throws IOException {
        for (String file : List.of("Roboto-Regular.ttf", "Roboto-Italic.ttf", "NotoSerif-Regular.ttf",
                "NotoNaskhArabic-Regular.ttf", "NotoNaskhArabic-Bold.ttf", "NotoSansCJK-Regular.ttc",
                "NotoSerifCJK-Regular.ttc", "NotoColorEmoji.ttf")) {
            Files.createFile(fontsDir.resolve(file));
        }
    }

    private List<String> getFallbackFontFiles(boolean bold, boolean italic) throws Exception {
        byte[] xml = FONTS_XML.getBytes(StandardCharsets.UTF_8);
        return AndroidFontFinderShim.getFallbackFontFiles(new ByteArrayInputStream(xml),
                fontsDir.toString(), bold, italic);
    }

    private List<String> paths(String... files) {
        return List.of(files).stream().map(f -> fontsDir + File.separator + f).toList();
    }

    @Test
    public void testFallbackFontFiles() throws Exception {
        assertEquals(paths("Roboto-Regular.ttf", "NotoNaskhArabic-Regular.ttf", "NotoSansCJK-Regular.ttc"),
                getFallbackFontFiles(false, false));
    }

    @Test
    public void testBoldFallbackFontFiles() throws Exception {
        assertEquals(paths("Roboto-Regular.ttf", "NotoNaskhArabic-Bold.ttf", "NotoSansCJK-Regular.ttc"),
                getFallbackFontFiles(true, false));
    }

    @Test
    public void testItalicFallbackFontFiles() throws Exception {
        assertEquals(paths("Roboto-Italic.ttf", "NotoNaskhArabic-Regular.ttf", "NotoSansCJK-Regular.ttc"),
                getFallbackFontFiles(false, true));
    }
}
