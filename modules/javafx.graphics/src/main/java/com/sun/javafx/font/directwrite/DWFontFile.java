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

package com.sun.javafx.font.directwrite;

import com.sun.javafx.font.Disposer;
import com.sun.javafx.font.FontStrikeDesc;
import com.sun.javafx.font.PrismFontFactory;
import com.sun.javafx.font.PrismFontFile;
import com.sun.javafx.font.PrismFontStrike;
import com.sun.javafx.geom.Path2D;
import com.sun.javafx.geom.RectBounds;
import com.sun.javafx.geom.transform.BaseTransform;
import com.sun.prism.BasicStroke;
import java.util.HashMap;

class DWFontFile extends PrismFontFile {
    private IDWriteFontFace fontFace;
    private DWDisposer disposer;

    DWFontFile(String name, String filename, int fIndex, boolean register,
               boolean embedded, boolean copy) throws Exception {
        this(name, filename, fIndex, 0, register, embedded, copy);
    }

    DWFontFile(String name, String filename, int fIndex, int instance, boolean register,
               boolean embedded, boolean copy) throws Exception {
        super(name, filename, fIndex, register, embedded, copy);
        if (instance > 0) {
            setVariationInstance(instance, name);
        }
        fontFace = createFontFace();

        if (PrismFontFactory.debugFonts) {
            if (fontFace == null) {
                System.err.println("Failed to create IDWriteFontFace for " + this);
            }
        }

        if (copy) {
            disposer = new DWDisposer(fontFace);
            Disposer.addRecord(this, disposer);
        }
    }

    private IDWriteFontFace createEmbeddedFontFace() {
        return createFileFontFace(OS.DWRITE_FONT_SIMULATIONS_NONE);
    }

    private IDWriteFontFace createFileFontFace(int simulation) {
        IDWriteFactory factory = DWFactory.getDWriteFactory();
        IDWriteFontFile fontFile = factory.CreateFontFileReference(getFileName());
        if (fontFile == null) return null;
        boolean[] isSupportedFontType = new boolean[1];
        int[] fontFileType = new int[1];
        int[] fontFaceType = new int[1];
        int[] numberOfFaces = new int[1];
        int hr = fontFile.Analyze(isSupportedFontType, fontFileType, fontFaceType, numberOfFaces);
        IDWriteFontFace face = null;
        if (hr == OS.S_OK && isSupportedFontType[0]) {
            int faceIndex = getFontIndex();
            face = factory.CreateFontFace(fontFaceType[0], fontFile, faceIndex, simulation);
        }
        fontFile.Release();
        return face;
    }

    private IDWriteFontFace createFontFace() {
        if (isEmbeddedFont()) {
            return createEmbeddedFontFace();
        }

        IDWriteFontCollection collection = DWFactory.getFontCollection();
        int index = collection.FindFamilyName(getFamilyName());
        if (index == -1) {
            /* This can happen when the family name reported by GDI does not
             * match family name in DirectWrite. For example, GDI reports
             * 'Arial Black' as family name while DirectWrite represents the
             * same font using family equals to 'Arial' and style equals to
             * DWRITE_FONT_WEIGHT_BLACK. The fix to try to create the font
             * using the font file.
             */
            return createEmbeddedFontFace();
        }

        IDWriteFontFamily family = collection.GetFontFamily(index);
        if (family == null) return null;
        int weight = isBold() ? OS.DWRITE_FONT_WEIGHT_BOLD :
                                OS.DWRITE_FONT_WEIGHT_NORMAL;
        int stretch = OS.DWRITE_FONT_STRETCH_NORMAL;
        int style = isItalic() ? OS.DWRITE_FONT_STYLE_ITALIC :
                                 OS.DWRITE_FONT_STYLE_NORMAL;
        IDWriteFont font = family.GetFirstMatchingFont(weight, stretch, style);
        family.Release();
        if (font == null) return null;
        IDWriteFontFace face = font.CreateFontFace();
        font.Release();
        return face;
    }

    IDWriteFontFace getFontFace() {
        return fontFace;
    }

    private static final float BOLD_STRENGTH = 1 / 50f;

    private final HashMap<Float, IDWriteFontFace> variableFaces = new HashMap<>();
    private HashMap<Long, Float> variableAdvances;

    synchronized IDWriteFontFace getFontFace(float size) {
        float[] values = fontFace == null ? null : getAxisValues(size);
        int simulation = fontFace == null ? 0 : getSynthesis();
        if (values == null && simulation == 0) {
            return fontFace;
        }
        Float key = values == null ? -1f : getOpticalSize(size);
        IDWriteFontFace face = variableFaces.get(key);
        if (face == null && !variableFaces.containsKey(key)) {
            if (values == null) {
                face = createFileFontFace(simulation);
            } else {
                IDWriteFactory factory = DWFactory.getDWriteFactory();
                IDWriteFontFile fontFile = factory.CreateFontFileReference(getFileName());
                if (fontFile != null) {
                    long ptr = OS.CreateVariableFontFace(factory.ptr, fontFile.ptr, getFontIndex(), getAxisTags(),
                                                         values, simulation);
                    fontFile.Release();
                    if (ptr != 0) {
                        face = new IDWriteFontFace(ptr);
                    }
                }
            }
            variableFaces.put(key, face);
        }
        return face != null ? face : fontFace;
    }

    @Override
    public float getAdvance(int glyphCode, float ptSize) {
        if (fontFace == null || (getAxisValues(ptSize) == null && getSynthesis() == 0)) {
            return super.getAdvance(glyphCode, ptSize);
        }
        return variableAdvance(glyphCode, ptSize) * ptSize;
    }

    private synchronized float variableAdvance(int glyphCode, float size) {
        if (variableAdvances == null) {
            variableAdvances = new HashMap<>();
        }
        long key = ((long) Float.floatToIntBits(getOpticalSize(size)) << 32) | (glyphCode & 0xffffffffL);
        Float advance = variableAdvances.get(key);
        if (advance == null) {
            DWRITE_GLYPH_METRICS metrics = getFontFace(size).GetDesignGlyphMetrics((short) glyphCode, false);
            advance = metrics == null ? 0f : metrics.advanceWidth / (float) getUnitsPerEm();
            variableAdvances.put(key, advance);
        }
        return advance;
    }

    Path2D getGlyphOutline(int gc, float size) {
        if (fontFace == null) return null;
        if (size == 0) return new Path2D();
        Path2D outline = getFontFace(size).GetGlyphRunOutline(size, (short)gc, false);
        if (outline == null || (getSynthesis() & SYNTHETIC_BOLD) == 0) {
            return outline;
        }
        float strength = size * BOLD_STRENGTH;
        BasicStroke stroke = new BasicStroke(strength, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 4f);
        Path2D bold = new Path2D(Path2D.WIND_NON_ZERO);
        bold.append(outline, false);
        bold.append(stroke.createStrokedShape(outline), false);
        bold.transform(BaseTransform.getTranslateInstance(strength / 2, 0));
        return bold;
    }

    RectBounds getBBox(int glyphCode, float size) {
        /* In coretext this is the bounds for the path of the glyph */
        float[] bb = new float[4];
        getGlyphBoundingBox(glyphCode, size, bb);
        return new RectBounds(bb[0], bb[1], bb[2], bb[3]);
    }

    @Override protected int[] createGlyphBoundingBox(int gc) {
        if (fontFace == null) return null;
        DWRITE_GLYPH_METRICS metrics = fontFace.GetDesignGlyphMetrics((short)gc, false);
        if (metrics == null) return null;
        int[] bb = new int[4];
        bb[0] = metrics.leftSideBearing;
        bb[1] = metrics.verticalOriginY - metrics.advanceHeight + metrics.bottomSideBearing;
        bb[2] = metrics.advanceWidth - metrics.rightSideBearing;
        bb[3] = metrics.verticalOriginY - metrics.topSideBearing;
        return bb;
    }

    @Override
    protected PrismFontStrike<DWFontFile> createStrike(float size, BaseTransform transform,
                                                       int aaMode, FontStrikeDesc desc) {
        return new DWFontStrike(this, size, transform, aaMode, desc);
    }

    /* This is called only for fonts where a temp file was created
     */
    @Override
    protected synchronized void disposeOnShutdown() {
        for (IDWriteFontFace face : variableFaces.values()) {
            if (face != null) {
                face.Release();
            }
        }
        variableFaces.clear();
        if (fontFace != null) {
            //If this isn't done, Windows won't delete the file, since
            // DW will have it open.
            if (disposer != null) {
                disposer.dispose();
            } else {
                fontFace.Release();
                if (PrismFontFactory.debugFonts) {
                    System.err.println("null disposer for " + fontFace);
                }
            }
            if (PrismFontFactory.debugFonts) {
                System.err.println("fontFace freed: " + fontFace);
            }
            fontFace = null;
        }
        super.disposeOnShutdown(); // deletes the file.
    }
}
