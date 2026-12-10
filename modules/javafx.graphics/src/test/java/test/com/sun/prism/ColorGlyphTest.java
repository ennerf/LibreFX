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

package test.com.sun.prism;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import com.sun.javafx.font.FontResource;
import com.sun.javafx.font.FontStrike;
import com.sun.javafx.font.Glyph;
import com.sun.javafx.geom.RectBounds;
import com.sun.javafx.geom.transform.BaseTransform;
import com.sun.javafx.scene.text.GlyphList;
import com.sun.prism.PixelFormat;
import com.sun.prism.ResourceFactory;
import com.sun.prism.Texture;
import com.sun.prism.impl.PlainGlyphList;
import org.junit.jupiter.api.Test;
import test.com.sun.javafx.sg.prism.TestGraphics;

import static org.junit.jupiter.api.Assertions.*;

public class ColorGlyphTest {

    private static final int COLOR = 100;

    private final List<Float> drawnAt = new ArrayList<>();
    private final List<RectBounds> drawnRects = new ArrayList<>();

    private final TestGraphics graphics = new TestGraphics() {
        @Override
        public ResourceFactory getResourceFactory() {
            Texture tex = stub(Texture.class, Map.of("getPixelFormat", args -> PixelFormat.BYTE_BGRA_PRE));
            return stub(ResourceFactory.class, Map.of("createTexture", args -> tex));
        }

        @Override
        public void drawTexture(Texture tex, float dx1, float dy1, float dx2, float dy2,
                                float sx1, float sy1, float sx2, float sy2) {
            drawnAt.add(dx1);
            drawnRects.add(new RectBounds(dx1, dy1, dx2, dy2));
        }
    };

    private final FontStrike strike = strike(BaseTransform.IDENTITY_TRANSFORM);

    @Test
    public void drawsEveryGlyphOfColorRun() {
        graphics.drawColorGlyph(glyphs(COLOR, COLOR + 1, COLOR + 2), strike, 5, 0, null, 0, 0);
        assertEquals(List.of(7f, 17f, 27f), drawnAt);
    }

    @Test
    public void drawsOnlyColorGlyphsOfMixedRun() {
        graphics.drawColorGlyph(glyphs(1, COLOR, 2), strike, 5, 0, null, 0, 0);
        assertEquals(List.of(17f), drawnAt);
    }

    @Test
    public void drawsAtUserSizeFromScaledStrike() {
        FontStrike scaled = strike(BaseTransform.getScaleInstance(2, 2));
        graphics.drawColorGlyph(glyphs(COLOR), scaled, 5, 10, null, 0, 0);
        assertEquals(List.of(new RectBounds(6, 8, 8, 9)), drawnRects);
    }

    @Test
    public void plainGlyphsOfMixedRun() {
        GlyphList gl = glyphs(1, COLOR, 2, COLOR + 1);
        GlyphList plain = PlainGlyphList.of(gl, strike.getFontResource());
        assertEquals(2, plain.getGlyphCount());
        assertEquals(1, plain.getGlyphCode(0));
        assertEquals(2, plain.getGlyphCode(1));
        assertEquals(20f, plain.getPosX(1));
        assertEquals(2, plain.getCharOffset(1));
    }

    @Test
    public void plainRunIsItsOwnPlainGlyphs() {
        GlyphList gl = glyphs(1, 2, 3);
        assertSame(gl, PlainGlyphList.of(gl, strike.getFontResource()));
    }

    @Test
    public void colorRunHasNoPlainGlyphs() {
        GlyphList gl = glyphs(COLOR, COLOR + 1);
        assertEquals(0, PlainGlyphList.of(gl, strike.getFontResource()).getGlyphCount());
    }

    private static FontStrike strike(BaseTransform tx) {
        return stub(FontStrike.class, Map.of(
                "getTransform", args -> tx,
                "getFontResource", args -> stub(FontResource.class, Map.of(
                        "hasColorGlyphs", a -> true,
                        "isColorGlyph", a -> (Integer) a[0] >= COLOR)),
                "getGlyph", args -> stub(Glyph.class, Map.of(
                        "getPixelData", a -> new byte[32],
                        "getWidth", a -> 16,
                        "getHeight", a -> 2,
                        "getOriginX", a -> 2,
                        "getOriginY", a -> -4))));
    }

    private static GlyphList glyphs(int... codes) {
        return stub(GlyphList.class, Map.of(
                "getGlyphCount", args -> codes.length,
                "getGlyphCode", args -> codes[(Integer) args[0]],
                "getPosX", args -> 10f * (Integer) args[0],
                "getPosY", args -> 0f,
                "getCharOffset", args -> args[0]));
    }

    private static <T> T stub(Class<T> type, Map<String, Function<Object[], Object>> methods) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type },
                (proxy, method, args) -> {
                    Function<Object[], Object> m = methods.get(method.getName());
                    return m != null ? m.apply(args) : null;
                }));
    }
}
