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
import javafx.scene.text.Font;
import org.junit.jupiter.api.Test;
import com.sun.javafx.scene.text.FontHelper;
import com.sun.javafx.scene.text.TextLayout;
import test.com.sun.javafx.pgstub.StubTextLayout;

public class PrismTextLayoutTest {

    @Test
    public void emptyTextDoesNotReuseTheCacheOfThePreviousText() {
        Object font = FontHelper.getNativeFont(Font.font("System", 10));
        TextLayout layout = new StubTextLayout(1000);
        layout.setContent("", font);
        float logicalHeight = layout.getBounds().getHeight();

        layout.setContent("emptyTextDoesNotReuseTheCacheOfThePreviousText", font);
        layout.getBounds();
        layout.setContent("", font);
        layout.setBoundsType(TextLayout.BOUNDS_CENTER);
        layout.getBounds();
        layout.setContent("", font);
        layout.setBoundsType(0);
        assertEquals(logicalHeight, layout.getBounds().getHeight());
    }
}
