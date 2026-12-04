/*
 * Copyright (c) 2013, 2014, Oracle and/or its affiliates. All rights reserved.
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

import com.sun.glass.ui.Screen;
import com.sun.javafx.font.DisposerRecord;
import com.sun.javafx.font.FontResource;
import com.sun.javafx.font.FontStrikeDesc;
import com.sun.javafx.font.Glyph;
import com.sun.javafx.font.PrismFontFactory;
import com.sun.javafx.font.PrismFontStrike;
import com.sun.javafx.geom.Path2D;
import com.sun.javafx.geom.Point2D;
import com.sun.javafx.geom.transform.BaseTransform;

class FTFontStrike extends PrismFontStrike<FTFontFile> {
    static final int SUBPIXEL_POSITIONS = 4;
    static final int SUBPIXEL_VARIANTS = SUBPIXEL_POSITIONS * SUBPIXEL_POSITIONS;
    private static final float SUBPIXEL_SIZE_LIMIT = 48;
    private static final boolean SUBPIXEL =
            (PrismFontFactory.getFontFactory().getSubPixelMode() & PrismFontFactory.SUB_PIXEL_ON) != 0;
    private static final boolean LCD_SHADER_SHIFT = PrismFontFactory.hasShaderPipeline();
    FT_Matrix matrix;
    float scaleX = 1;
    float scaleY = 1;

    protected FTFontStrike(FTFontFile fontResource, float size,
                              BaseTransform tx, int aaMode,
                              FontStrikeDesc desc) {
        super(fontResource, size, tx, aaMode, desc);
        float maxDim = PrismFontFactory.getFontSizeLimit();
        if (tx.isTranslateOrIdentity()) {
            drawShapes = size > maxDim;
        } else {
            BaseTransform tx2d = getTransform();
            if (tx2d.getMxy() == 0 && tx2d.getMyx() == 0 && tx2d.getMxx() == tx2d.getMyy()
                    && isScreenScale((float) tx2d.getMxx())) {
                scaleX = (float) tx2d.getMxx();
                scaleY = (float) tx2d.getMyy();
            } else {
                matrix = new FT_Matrix();
                /* Fixed 16.16 to int */
                matrix.xx = (int)( tx2d.getMxx() * 65536.0f);
                matrix.yx = (int)(-tx2d.getMyx() * 65536.0f); /*Inverted coordinates system */
                matrix.xy = (int)(-tx2d.getMxy() * 65536.0f); /*Inverted coordinates system */
                matrix.yy = (int)( tx2d.getMyy() * 65536.0f);
            }

            if (Math.abs(tx2d.getMxx() * size) > maxDim ||
                Math.abs(tx2d.getMyx() * size) > maxDim ||
                Math.abs(tx2d.getMxy() * size) > maxDim ||
                Math.abs(tx2d.getMyy() * size) > maxDim)
            {
                drawShapes = true;
            }
        }
    }

    private static boolean isScreenScale(float scale) {
        for (Screen screen : Screen.getScreens()) {
            if (Math.abs(screen.getRecommendedOutputScaleX() - scale) < 0.001f) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected DisposerRecord createDisposer(FontStrikeDesc desc) {
        return null;
    }

    @Override
    protected Glyph createGlyph(int glyphCode) {
        return new FTGlyph(this, glyphCode, drawShapes);
    }

    @Override
    protected Path2D createGlyphOutline(int glyphCode) {
        FTFontFile fontResource = getFontResource();
        return fontResource.createGlyphOutline(glyphCode, getSize());
    }

    void initGlyph(FTGlyph glyph, int subPixel) {
        FTFontFile fontResource = getFontResource();
        fontResource.initGlyph(glyph, this, subPixel);
    }

    @Override
    public boolean hasSubpixelPositions() {
        int mode = getAAMode();
        return SUBPIXEL && matrix == null
                && (mode == FontResource.AA_GREYSCALE || (mode == FontResource.AA_LCD && !LCD_SHADER_SHIFT))
                && getSize() * scaleX < SUBPIXEL_SIZE_LIMIT;
    }

    @Override
    public int getQuantizedPosition(Point2D point) {
        if (hasSubpixelPositions()) {
            float x = point.x + 0.5f / SUBPIXEL_POSITIONS;
            float whole = (float) Math.floor(x);
            point.x = whole;
            int bin = (int) ((x - whole) * SUBPIXEL_POSITIONS);
            if (isUnhinted()) {
                float y = point.y + 0.5f / SUBPIXEL_POSITIONS;
                float wholeY = (float) Math.floor(y);
                point.y = wholeY;
                bin += (int) ((y - wholeY) * SUBPIXEL_POSITIONS) * SUBPIXEL_POSITIONS;
            } else {
                point.y = Math.round(point.y);
            }
            return bin;
        }
        return super.getQuantizedPosition(point);
    }

}
