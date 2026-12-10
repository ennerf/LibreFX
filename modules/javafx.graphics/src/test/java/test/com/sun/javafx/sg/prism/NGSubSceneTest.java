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

package test.com.sun.javafx.sg.prism;

import com.sun.javafx.sg.prism.NGGroup;
import com.sun.javafx.sg.prism.NGSubScene;
import com.sun.prism.Graphics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class NGSubSceneTest {

    @Test
    public void testOffscreenRttGetsPixelScaleOfTransform() {
        float[] pixelScale = new float[2];
        NGGroup root = new NGGroup() {
            @Override
            protected void renderContent(Graphics g) {
                pixelScale[0] = g.getPixelScaleFactorX();
                pixelScale[1] = g.getPixelScaleFactorY();
            }
        };
        NGSubScene subScene = new NGSubScene(false, false);
        subScene.setWidth(100);
        subScene.setHeight(50);
        subScene.setRoot(root);

        // An offscreen image's graphics carries the device scale in its transform with pixel scale 1
        Graphics g = new TestGraphics(400, 200);
        g.scale(2, 3);
        subScene.render(g);

        assertEquals(2, pixelScale[0], 1e-6);
        assertEquals(3, pixelScale[1], 1e-6);
    }
}
