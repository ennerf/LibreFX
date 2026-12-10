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

package com.sun.prism.impl;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import com.sun.javafx.font.CompositeFontResource;
import com.sun.javafx.font.FontResource;
import com.sun.javafx.geom.Point2D;
import com.sun.javafx.geom.RectBounds;
import com.sun.javafx.scene.text.GlyphList;
import com.sun.javafx.scene.text.TextSpan;

/**
 * The glyphs of a run that are not color glyphs, drawn as masks or shapes
 * after the color glyphs of the same run were drawn as images.
 */
public final class PlainGlyphList implements GlyphList {

    private final GlyphList gl;
    private final int[] indices;

    private PlainGlyphList(GlyphList gl, int[] indices) {
        this.gl = gl;
        this.indices = indices;
    }

    /**
     * Returns {@code gl} itself if it holds no color glyph, otherwise
     * a list of its other glyphs.
     */
    public static GlyphList of(GlyphList gl, FontResource fr) {
        if (!hasColorGlyphs(gl, fr)) {
            return gl;
        }
        int count = gl.getGlyphCount();
        int first = 0;
        while (first < count && !fr.isColorGlyph(gl.getGlyphCode(first))) {
            first++;
        }
        if (first == count) {
            return gl;
        }
        int[] indices = new int[count - 1];
        int n;
        for (n = 0; n < first; n++) {
            indices[n] = n;
        }
        for (int i = first + 1; i < count; i++) {
            if (!fr.isColorGlyph(gl.getGlyphCode(i))) {
                indices[n++] = i;
            }
        }
        return new PlainGlyphList(gl, Arrays.copyOf(indices, n));
    }

    private static boolean hasColorGlyphs(GlyphList gl, FontResource fr) {
        if (!(fr instanceof CompositeFontResource cfr)) {
            return fr.hasColorGlyphs();
        }
        int slot = -1;
        for (int i = 0; i < gl.getGlyphCount(); i++) {
            int glyphSlot = gl.getGlyphCode(i) >>> 24;
            if (glyphSlot != slot) {
                slot = glyphSlot;
                if (cfr.getSlotResource(slot).hasColorGlyphs()) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public int getGlyphCount() {
        return indices.length;
    }

    @Override
    public int getGlyphCode(int glyphIndex) {
        return gl.getGlyphCode(indices[glyphIndex]);
    }

    @Override
    public float getPosX(int glyphIndex) {
        return gl.getPosX(indices[glyphIndex]);
    }

    @Override
    public float getPosY(int glyphIndex) {
        return gl.getPosY(indices[glyphIndex]);
    }

    @Override
    public float getWidth() {
        return gl.getWidth();
    }

    @Override
    public float getHeight() {
        return gl.getHeight();
    }

    @Override
    public RectBounds getLineBounds() {
        return gl.getLineBounds();
    }

    @Override
    public Point2D getLocation() {
        return gl.getLocation();
    }

    @Override
    public int getCharOffset(int glyphIndex) {
        return gl.getCharOffset(indices[glyphIndex]);
    }

    @Override
    public boolean isComplex() {
        return gl.isComplex();
    }

    @Override
    public TextSpan getTextSpan() {
        return gl.getTextSpan();
    }

    @Override
    public boolean isLinebreak() {
        return gl.isLinebreak();
    }

    @Override
    public int getStart() {
        return gl.getStart();
    }

    @Override
    public int getOffsetAtX(float x, AtomicBoolean trailing) {
        return gl.getOffsetAtX(x, trailing);
    }
}
