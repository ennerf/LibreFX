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

import java.util.concurrent.atomic.AtomicBoolean;

import com.sun.javafx.text.TextRun;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TextRunTest {

    private static TextRun run(byte level, int[] charIndices) {
        TextRun run = new TextRun(0, 2, level, true, 0, null, 0, false);
        float[] positions = {0, 0, 10, 0, 20, 0, 30, 0};
        run.shape(3, new int[] {1, 2, 3}, positions, charIndices);
        return run;
    }

    @Test
    public void testOffsetAtXInsideClusterLTR() {
        TextRun run = run((byte) 0, new int[] {0, 0, 1});
        AtomicBoolean trailing = new AtomicBoolean();

        assertEquals(0, run.getOffsetAtX(8, trailing));
        assertFalse(trailing.get());

        assertEquals(0, run.getOffsetAtX(12, trailing));
        assertTrue(trailing.get());

        assertEquals(1, run.getOffsetAtX(26, trailing));
        assertTrue(trailing.get());
    }

    @Test
    public void testOffsetAtXInsideClusterRTL() {
        TextRun run = run((byte) 1, new int[] {1, 0, 0});
        AtomicBoolean trailing = new AtomicBoolean();

        assertEquals(1, run.getOffsetAtX(4, trailing));
        assertTrue(trailing.get());

        assertEquals(0, run.getOffsetAtX(18, trailing));
        assertTrue(trailing.get());

        assertEquals(0, run.getOffsetAtX(22, trailing));
        assertFalse(trailing.get());
    }
}
