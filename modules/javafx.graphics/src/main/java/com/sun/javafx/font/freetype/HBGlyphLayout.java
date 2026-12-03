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

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandle;
import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;

import com.sun.javafx.font.CharToGlyphMapper;
import com.sun.javafx.font.CompositeFontResource;
import com.sun.javafx.font.FontResource;
import com.sun.javafx.font.FontStrike;
import com.sun.javafx.font.PGFont;
import com.sun.javafx.text.GlyphLayout;
import com.sun.javafx.text.GlyphLayoutManager;
import com.sun.javafx.text.TextRun;

import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_FLOAT;
import static java.lang.foreign.ValueLayout.JAVA_INT;

public class HBGlyphLayout extends GlyphLayout {
    private static final int HB_DIRECTION_LTR = 4;
    private static final int HB_DIRECTION_RTL = 5;
    private static final int GLYPH_INFO_SIZE = 20;
    private static final int GLYPH_POSITION_SIZE = 20;

    private static final Linker LINKER = Linker.nativeLinker();
    private static final SymbolLookup LIBRARY = SymbolLookup.libraryLookup("libharfbuzz.so.0", Arena.global());

    private static final MethodHandle BLOB_CREATE_FROM_FILE = function("hb_blob_create_from_file",
            FunctionDescriptor.of(ADDRESS, ADDRESS));
    private static final MethodHandle BLOB_DESTROY = function("hb_blob_destroy", FunctionDescriptor.ofVoid(ADDRESS));
    private static final MethodHandle FACE_CREATE = function("hb_face_create",
            FunctionDescriptor.of(ADDRESS, ADDRESS, JAVA_INT));
    private static final MethodHandle FACE_GET_UPEM = function("hb_face_get_upem",
            FunctionDescriptor.of(JAVA_INT, ADDRESS));
    private static final MethodHandle FACE_DESTROY = function("hb_face_destroy", FunctionDescriptor.ofVoid(ADDRESS));
    private static final MethodHandle FONT_CREATE = function("hb_font_create",
            FunctionDescriptor.of(ADDRESS, ADDRESS));
    private static final MethodHandle FONT_SET_NAMED_INSTANCE = function("hb_font_set_var_named_instance",
            FunctionDescriptor.ofVoid(ADDRESS, JAVA_INT));
    private static final MethodHandle FONT_SET_COORDS = function("hb_font_set_var_coords_design",
            FunctionDescriptor.ofVoid(ADDRESS, ADDRESS, JAVA_INT));
    private static final MethodHandle BUFFER_CREATE = function("hb_buffer_create", FunctionDescriptor.of(ADDRESS));
    private static final MethodHandle BUFFER_CLEAR = function("hb_buffer_clear_contents",
            FunctionDescriptor.ofVoid(ADDRESS));
    private static final MethodHandle BUFFER_ADD_UTF16 = LINKER.downcallHandle(
            LIBRARY.find("hb_buffer_add_utf16").orElseThrow(),
            FunctionDescriptor.ofVoid(ADDRESS, ADDRESS, JAVA_INT, JAVA_INT, JAVA_INT),
            Linker.Option.critical(true));
    private static final MethodHandle BUFFER_SET_DIRECTION = function("hb_buffer_set_direction",
            FunctionDescriptor.ofVoid(ADDRESS, JAVA_INT));
    private static final MethodHandle BUFFER_GUESS = function("hb_buffer_guess_segment_properties",
            FunctionDescriptor.ofVoid(ADDRESS));
    private static final MethodHandle BUFFER_GET_LENGTH = function("hb_buffer_get_length",
            FunctionDescriptor.of(JAVA_INT, ADDRESS));
    private static final MethodHandle BUFFER_GET_INFOS = function("hb_buffer_get_glyph_infos",
            FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS));
    private static final MethodHandle BUFFER_GET_POSITIONS = function("hb_buffer_get_glyph_positions",
            FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS));
    private static final MethodHandle SHAPE = function("hb_shape",
            FunctionDescriptor.ofVoid(ADDRESS, ADDRESS, ADDRESS, JAVA_INT));

    private record Font(MemorySegment font, int upem) {}

    private static final Font NO_FONT = new Font(MemorySegment.NULL, 0);
    private record FontKey(FontResource resource, float opticalSize) {}

    private static final ConcurrentHashMap<FontKey, Font> FONTS = new ConcurrentHashMap<>();

    private final MemorySegment buffer;
    private int[] glyphs = new int[64];
    private float[] positions = new float[130];
    private int[] indices = new int[64];
    private int count;
    private float penX;

    public HBGlyphLayout() {
        try {
            buffer = (MemorySegment) BUFFER_CREATE.invokeExact();
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    private static MethodHandle function(String name, FunctionDescriptor descriptor) {
        return LINKER.downcallHandle(LIBRARY.find(name).orElseThrow(), descriptor);
    }

    private static Font createFont(FontResource resource, float size) {
        if (!(resource instanceof FTFontFile file)) {
            return NO_FONT;
        }
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment blob = (MemorySegment) BLOB_CREATE_FROM_FILE.invokeExact(
                    arena.allocateFrom(file.getFileName()));
            MemorySegment face = (MemorySegment) FACE_CREATE.invokeExact(blob, file.fontIndex());
            BLOB_DESTROY.invokeExact(blob);
            int upem = (int) FACE_GET_UPEM.invokeExact(face);
            MemorySegment font = (MemorySegment) FONT_CREATE.invokeExact(face);
            FACE_DESTROY.invokeExact(face);
            if (file.getVariationInstance() > 0) {
                FONT_SET_NAMED_INSTANCE.invokeExact(font, file.getVariationInstance() - 1);
            }
            float[] coords = file.getVariationCoords(size);
            if (coords != null) {
                FONT_SET_COORDS.invokeExact(font, arena.allocateFrom(JAVA_FLOAT, coords), coords.length);
            }
            return upem > 0 ? new Font(font, upem) : NO_FONT;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    @Override
    public void layout(TextRun run, PGFont font, FontStrike strike, char[] text) {
        FontResource resource = font.getFontResource();
        CompositeFontResource composite = resource instanceof CompositeFontResource c ? c : null;
        int start = run.getStart();
        int length = run.getLength();
        boolean rtl = (run.getLevel() & 1) != 0;
        float size = font.getSize();
        MemorySegment chars = MemorySegment.ofArray(text).asSlice(2L * start, 2L * length);
        count = 0;
        penX = 0;

        if (composite == null) {
            shape(chars, length, 0, length, rtl, resource, 0, size);
        } else {
            CharToGlyphMapper mapper = composite.getGlyphMapper();
            int[] bounds = new int[length + 1];
            int[] slots = new int[length];
            int segments = 0;
            int slot = -1;
            for (int i = 0; i < length; ) {
                int codePoint = Character.codePointAt(text, start + i, start + length);
                int glyph = mapper.charToGlyph(codePoint);
                int charSlot = glyph >>> 24;
                if ((glyph & 0x00ffffff) == 0 && slot != -1) {
                    charSlot = slot;
                }
                if (charSlot != slot) {
                    bounds[segments] = i;
                    slots[segments++] = charSlot;
                    slot = charSlot;
                }
                i += Character.charCount(codePoint);
            }
            bounds[segments] = length;
            for (int s = 0; s < segments; s++) {
                int segment = rtl ? segments - 1 - s : s;
                shape(chars, length, bounds[segment], bounds[segment + 1] - bounds[segment], rtl,
                        composite.getSlotResource(slots[segment]), slots[segment], size);
            }
        }

        float[] pos = Arrays.copyOf(positions, (count + 1) << 1);
        pos[count << 1] = penX;
        run.shape(count, Arrays.copyOf(glyphs, count), pos, Arrays.copyOf(indices, count));
    }

    private void shape(MemorySegment chars, int length, int offset, int itemLength, boolean rtl,
                       FontResource resource, int slot, float size) {
        float opticalSize = resource instanceof FTFontFile file ? file.getOpticalSize(size) : -1;
        Font font = FONTS.computeIfAbsent(new FontKey(resource, opticalSize), key -> createFont(resource, size));
        if (font == NO_FONT) {
            return;
        }
        try {
            BUFFER_CLEAR.invokeExact(buffer);
            BUFFER_ADD_UTF16.invokeExact(buffer, chars, length, offset, itemLength);
            BUFFER_SET_DIRECTION.invokeExact(buffer, rtl ? HB_DIRECTION_RTL : HB_DIRECTION_LTR);
            BUFFER_GUESS.invokeExact(buffer);
            SHAPE.invokeExact(font.font(), buffer, MemorySegment.NULL, 0);
            int n = (int) BUFFER_GET_LENGTH.invokeExact(buffer);
            if (n == 0) {
                return;
            }
            MemorySegment infos = ((MemorySegment) BUFFER_GET_INFOS.invokeExact(buffer, MemorySegment.NULL))
                    .reinterpret((long) n * GLYPH_INFO_SIZE);
            MemorySegment advances = ((MemorySegment) BUFFER_GET_POSITIONS.invokeExact(buffer, MemorySegment.NULL))
                    .reinterpret((long) n * GLYPH_POSITION_SIZE);
            if (count + n > glyphs.length) {
                int capacity = Math.max(count + n, glyphs.length * 2);
                glyphs = Arrays.copyOf(glyphs, capacity);
                indices = Arrays.copyOf(indices, capacity);
                positions = Arrays.copyOf(positions, (capacity + 1) << 1);
            }
            float scale = size / font.upem();
            for (int i = 0; i < n; i++) {
                long info = (long) i * GLYPH_INFO_SIZE;
                long position = (long) i * GLYPH_POSITION_SIZE;
                glyphs[count] = (slot << 24) | (infos.get(JAVA_INT, info) & 0x00ffffff);
                indices[count] = infos.get(JAVA_INT, info + 8);
                positions[count << 1] = penX + advances.get(JAVA_INT, position + 8) * scale;
                positions[(count << 1) + 1] = -advances.get(JAVA_INT, position + 12) * scale;
                penX += advances.get(JAVA_INT, position) * scale;
                count++;
            }
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    @Override
    public void dispose() {
        GlyphLayoutManager.dispose(this);
    }
}
