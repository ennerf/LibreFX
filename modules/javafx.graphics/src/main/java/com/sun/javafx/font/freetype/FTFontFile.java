/*
 * Copyright (c) 2013, 2025, Oracle and/or its affiliates. All rights reserved.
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

package com.sun.javafx.font.freetype;

import java.lang.invoke.MethodHandle;
import java.lang.foreign.ValueLayout;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.Linker;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Arena;
import com.sun.javafx.font.Disposer;
import com.sun.javafx.font.FontResource;
import com.sun.javafx.font.FontStrikeDesc;
import com.sun.javafx.font.PrismFontFactory;
import com.sun.javafx.font.PrismFontFile;
import com.sun.javafx.font.PrismFontStrike;
import com.sun.javafx.geom.Path2D;
import com.sun.javafx.geom.transform.Affine2D;
import com.sun.javafx.geom.transform.BaseTransform;

class FTFontFile extends PrismFontFile {
    /*
     * Font files can be accessed by several threads. In general this are the
     * JFX thread (measuring) and the Prism thread (rendering). But, if a Text
     * node is no connected a Scene it can be used in any user thread, thus a
     * font resource can be accessed from any thread.
     *
     * Freetype resources are not thread safe. In this implementation each font
     * resources has its own FT_Face and FT_Library, and while it permits these
     * resources be used by different threads it does not allow concurrent access.
     * This is enforced by converging all operation (from FTFontStrike and
     * FTGlyph) to this object and synchronizing the access to the native
     * resources using the same lock.
     */
    private long library;
    private long face;
    private FTDisposer disposer;

    FTFontFile(String name, String filename, int fIndex, boolean register,
               boolean embedded, boolean copy) throws Exception {
        super(name, filename, fIndex, register, embedded, copy);
        init();
    }

    FTFontFile(String name, String filename, int fIndex, int instance, boolean register,
               boolean embedded, boolean copy) throws Exception {
        super(name, filename, fIndex, register, embedded, copy);
        setVariationInstance(instance, name);
        init();
    }

    private static final class Variations {
        static final MethodHandle SET_COORDS = Linker.nativeLinker().downcallHandle(
                SymbolLookup.libraryLookup("libfreetype.so.6", Arena.global())
                        .find("FT_Set_Var_Design_Coordinates").orElseThrow(),
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG,
                        ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }

    private static final class Synthesis {
        static final SymbolLookup LIBRARY = SymbolLookup.libraryLookup("libfreetype.so.6", Arena.global());
        static final MethodHandle EMBOLDEN = Linker.nativeLinker().downcallHandle(
                LIBRARY.find("FT_GlyphSlot_Embolden").orElseThrow(),
                FunctionDescriptor.ofVoid(ValueLayout.JAVA_LONG));
        static final MethodHandle RENDER = Linker.nativeLinker().downcallHandle(
                LIBRARY.find("FT_Render_Glyph").orElseThrow(),
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG, ValueLayout.JAVA_INT));
        static final long GLYPH_SLOT_OFFSET = 152;
        static final long SLANT = 0x3333;
        static final int RENDER_MODE_NORMAL = 0;
        static final int RENDER_MODE_LCD = 3;
    }

    private long glyphSlot() {
        return MemorySegment.ofAddress(face).reinterpret(Synthesis.GLYPH_SLOT_OFFSET + 8)
                .get(ValueLayout.JAVA_LONG, Synthesis.GLYPH_SLOT_OFFSET);
    }

    private void embolden() {
        try {
            Synthesis.EMBOLDEN.invokeExact(glyphSlot());
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    private int render(boolean lcd) {
        try {
            return (int) Synthesis.RENDER.invokeExact(glyphSlot(),
                    lcd ? Synthesis.RENDER_MODE_LCD : Synthesis.RENDER_MODE_NORMAL);
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    private float[] appliedCoords;

    private void applyVariations(float size) {
        float[] coords = getVariationCoords(size);
        if (coords == null || java.util.Arrays.equals(coords, appliedCoords)) {
            return;
        }
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment fixed = arena.allocate(ValueLayout.JAVA_LONG, coords.length);
            for (int i = 0; i < coords.length; i++) {
                fixed.setAtIndex(ValueLayout.JAVA_LONG, i, Math.round(coords[i] * 65536.0));
            }
            int error = (int) Variations.SET_COORDS.invokeExact(face, coords.length, fixed);
            if (error == 0) {
                appliedCoords = coords;
            }
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    private java.util.HashMap<Long, Float> variableAdvances;

    @Override
    public float getAdvance(int glyphCode, float ptSize) {
        float opticalSize = getOpticalSize(ptSize);
        if (getVariationInstance() == 0 && opticalSize < 0) {
            return super.getAdvance(glyphCode, ptSize);
        }
        return variableAdvance(glyphCode, ptSize, opticalSize) * ptSize;
    }

    private synchronized float variableAdvance(int glyphCode, float size, float opticalSize) {
        if (variableAdvances == null) {
            variableAdvances = new java.util.HashMap<>();
        }
        long key = ((long) Float.floatToIntBits(opticalSize) << 32) | (glyphCode & 0xffffffffL);
        Float advance = variableAdvances.get(key);
        if (advance == null) {
            applyVariations(size);
            OSFreetype.FT_Set_Char_Size(face, 0, 1024 * 64, 72, 72);
            OSFreetype.FT_Set_Transform(face, null, 0, 0);
            OSFreetype.FT_Load_Glyph(face, glyphCode, OSFreetype.FT_LOAD_NO_HINTING | OSFreetype.FT_LOAD_NO_BITMAP);
            FT_GlyphSlotRec glyphRec = OSFreetype.getGlyphSlot(face);
            advance = glyphRec == null ? 0f : glyphRec.linearHoriAdvance / 65536.0f / 1024f;
            variableAdvances.put(key, advance);
        }
        return advance;
    }

    private synchronized void init() throws Exception {
        long[] ptr = new long[1];
        int error = OSFreetype.FT_Init_FreeType(ptr);
        if (error != 0) {
            throw new Exception("FT_Init_FreeType Failed error " + error);
        }
        library = ptr[0];
        if (FTFactory.LCD_SUPPORT) {
            OSFreetype.FT_Library_SetLcdFilter(library, OSFreetype.FT_LCD_FILTER_DEFAULT);
        }

        String file = getFileName();
        int fontIndex = getFontIndex();
        /* Freetype expects 'a standard C string' */
        byte[] buffer = (file+"\0").getBytes();
        error = OSFreetype.FT_New_Face(library, buffer, fontIndex | ((long) getVariationInstance() << 16), ptr);
        if (error != 0) {
            throw new Exception("FT_New_Face Failed error " + error +
                                " Font File " + file +
                                " Font Index " + fontIndex);
        }
        face = ptr[0];

        if (!isRegistered()) {
            disposer = new FTDisposer(library, face);
            Disposer.addRecord(this, disposer);
        }
    }

    int fontIndex() {
        return getFontIndex();
    }

    @Override
    protected PrismFontStrike<?> createStrike(float size, BaseTransform transform,
                                              int aaMode, FontStrikeDesc desc) {
        return new FTFontStrike(this, size, transform, aaMode, desc);
    }

    @Override
    protected synchronized int[] createGlyphBoundingBox(int gc) {
        int flags = OSFreetype.FT_LOAD_NO_SCALE;
        OSFreetype.FT_Load_Glyph(face, gc, flags);
        int[] bbox = new int[4];
        FT_GlyphSlotRec glyphRec = OSFreetype.getGlyphSlot(face);
        if (glyphRec != null && glyphRec.metrics != null) {
            FT_Glyph_Metrics gm = glyphRec.metrics;
            bbox[0] = (int)gm.horiBearingX;
            bbox[1] = (int)(gm.horiBearingY - gm.height);
            bbox[2] = (int)(gm.horiBearingX + gm.width);
            bbox[3] = (int)gm.horiBearingY;
        }
        return bbox;
    }

    synchronized Path2D createGlyphOutline(int gc, float size) {
        int size26dot6 = (int)(size * 64);
        applyVariations(size);
        OSFreetype.FT_Set_Char_Size(face, 0, size26dot6, 72, 72);
        int flags = OSFreetype.FT_LOAD_NO_HINTING | OSFreetype.FT_LOAD_NO_BITMAP | OSFreetype.FT_LOAD_IGNORE_TRANSFORM;
        OSFreetype.FT_Load_Glyph(face, gc, flags);
        if ((getSynthesis() & SYNTHETIC_BOLD) != 0) {
            embolden();
        }
        Path2D path = OSFreetype.FT_Outline_Decompose(face);
        if (path != null && (getSynthesis() & SYNTHETIC_ITALIC) != 0) {
            path.transform(new Affine2D(1, 0, -Synthesis.SLANT / 65536.0, 1, 0, 0));
        }
        return path;
    }

    synchronized void initGlyph(FTGlyph glyph, FTFontStrike strike, int subPixel) {
        float size = strike.getSize();
        if (size == 0) {
            glyph.buffer = new byte[0];
            glyph.bitmap = new FT_Bitmap();
            return;
        }
        applyVariations(size);
        boolean bold = (getSynthesis() & SYNTHETIC_BOLD) != 0;
        boolean italic = (getSynthesis() & SYNTHETIC_ITALIC) != 0;
        FT_Matrix matrix = strike.matrix;
        float boldScale = 1;
        if (bold && matrix != null) {
            double determinant = (double) matrix.xx * matrix.yy - (double) matrix.xy * matrix.yx;
            boldScale = (float) (Math.sqrt(Math.abs(determinant)) / 65536.0);
            if (boldScale > 0 && boldScale != 1) {
                FT_Matrix normalized = new FT_Matrix();
                normalized.xx = Math.round(matrix.xx / boldScale);
                normalized.xy = Math.round(matrix.xy / boldScale);
                normalized.yx = Math.round(matrix.yx / boldScale);
                normalized.yy = Math.round(matrix.yy / boldScale);
                matrix = normalized;
            } else {
                boldScale = 1;
            }
        }
        OSFreetype.FT_Set_Char_Size(face, (int)(size * strike.scaleX * boldScale * 64),
                                    (int)(size * strike.scaleY * boldScale * 64), 72, 72);

        boolean lcd = strike.getAAMode() == FontResource.AA_LCD &&
                      FTFactory.LCD_SUPPORT;

        int flags = (bold ? 0 : OSFreetype.FT_LOAD_RENDER) | OSFreetype.FT_LOAD_NO_BITMAP;
        FT_Matrix slanted = matrix;
        if (italic) {
            slanted = new FT_Matrix();
            slanted.xx = matrix != null ? matrix.xx : 0x10000;
            slanted.yx = matrix != null ? matrix.yx : 0;
            slanted.xy = (matrix != null ? matrix.xy : 0) + slanted.xx * Synthesis.SLANT / 0x10000;
            slanted.yy = (matrix != null ? matrix.yy : 0x10000) + slanted.yx * Synthesis.SLANT / 0x10000;
        }
        if (matrix != null) {
            OSFreetype.FT_Set_Transform(face, slanted, 0, 0);
        } else {
            int n = FTFontStrike.SUBPIXEL_POSITIONS;
            OSFreetype.FT_Set_Transform(face, slanted, (subPixel % n) * 64 / n, -(subPixel / n) * 64 / n);
        }
        if (lcd) {
            flags |= OSFreetype.FT_LOAD_NO_HINTING | OSFreetype.FT_LOAD_TARGET_LCD;
        } else if (matrix != null || strike.isUnhinted()) {
            flags |= OSFreetype.FT_LOAD_NO_HINTING | OSFreetype.FT_LOAD_TARGET_NORMAL;
        } else {
            flags |= OSFreetype.FT_LOAD_TARGET_LIGHT;
        }

        int glyphCode = glyph.getGlyphCode();
        int error = OSFreetype.FT_Load_Glyph(face, glyphCode, flags);
        if (error != 0) {
            if (PrismFontFactory.debugFonts) {
                System.err.println("FT_Load_Glyph failed " + error +
                                   " glyph code " + glyphCode +
                                   " load falgs " + flags);
            }
            return;
        }

        FT_GlyphSlotRec unchanged = null;
        if (bold) {
            unchanged = OSFreetype.getGlyphSlot(face);
            embolden();
            if (render(lcd) != 0) {
                return;
            }
        }

        FT_GlyphSlotRec glyphRec = OSFreetype.getGlyphSlot(face);
        if (glyphRec == null) return;
        FT_Bitmap bitmap = glyphRec.bitmap;
        if (bitmap == null) return;
        int pixelMode = bitmap.pixel_mode;
        int width = bitmap.width;
        int height = bitmap.rows;
        int pitch = bitmap.pitch;
        if (pixelMode != OSFreetype.FT_PIXEL_MODE_GRAY && pixelMode != OSFreetype.FT_PIXEL_MODE_LCD) {
            /* This procedure only requests FT_RENDER_MODE_NORMAL and FT_RENDER_MODE_LCD,
             * and for its output is expects FT_PIXEL_MODE_GRAY and FT_PIXEL_MODE_LCD, respectively.
             * But it is possible the requested rendering mode is not supported and a different
             * output is returned by Freetype. For example, a FT_PIXEL_MODE_MONO can be returned
             * if the font contains a bitmap for the given glyph code.
             */
            if (PrismFontFactory.debugFonts) {
                System.err.println("Unexpected pixel mode: " + pixelMode +
                                   " glyph code " + glyphCode +
                                   " load falgs " + flags);
            }
            return;
        }
        byte[] buffer;
        if (width != 0 && height != 0) {
            buffer = OSFreetype.getBitmapData(face);
            if (buffer != null && pitch != width) {
                /* Common for LCD glyphs */
                byte[] newBuffer = new byte[width * height];
                int src = 0, dst = 0;
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < width; x++) {
                        newBuffer[dst + x] = buffer[src + x];
                    }
                    dst += width;
                    src += pitch;
                }
                buffer = newBuffer;
            }
        } else {
            /* white space */
            buffer = new byte[0];
        }

        glyph.buffer = buffer;
        glyph.bitmap = bitmap;
        glyph.bitmap_left = glyphRec.bitmap_left;
        glyph.bitmap_top = glyphRec.bitmap_top;
        FT_GlyphSlotRec advances = unchanged != null ? unchanged : glyphRec;
        glyph.advanceX = advances.advance_x / 64f;    /* Fixed 26.6*/
        glyph.advanceY = advances.advance_y / 64f;
        glyph.userAdvance = advances.linearHoriAdvance / 65536.0f / strike.scaleX / boldScale; /* Fixed 16.16 */
        glyph.lcd = lcd;
    }
}
