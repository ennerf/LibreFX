/*
 * Copyright (c) 2013, 2026, Oracle and/or its affiliates. All rights reserved.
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

import com.sun.javafx.geom.Shape;
import com.sun.javafx.geom.transform.BaseTransform;
import com.sun.javafx.scene.NodeHelper;
import com.sun.javafx.sg.prism.NGNodeShim;
import com.sun.javafx.sg.prism.NGRegion;
import com.sun.prism.Texture;
import javafx.geometry.Insets;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 */
public class NGRegionTest {
    @Test
    public void setOpaqueInsetsInvalidatesOpaqueRegion() {
        NGRegion r = new NGRegion();
        r.getOpaqueRegion(); // Forces to validate the opaque region
        assertFalse(NGNodeShim.isOpaqueRegionInvalid(r)); // sanity check
        r.setOpaqueInsets(0, 0, 0, 0);
        assertTrue(NGNodeShim.isOpaqueRegionInvalid(r));
    }

    @Test
    public void updateShapeInvalidatesOpaqueRegion() {
        NGRegion r = new NGRegion();
        r.getOpaqueRegion(); // Forces to validate the opaque region
        assertFalse(NGNodeShim.isOpaqueRegionInvalid(r)); // sanity check
        r.updateShape(null, true, false, false); // Actual values don't matter
        assertTrue(NGNodeShim.isOpaqueRegionInvalid(r));
    }

    // JDK-8112908: We change the shape internally and call this same method, so it
    // needs to invalidate the opaque region.
    @Test
    public void updateShapeToSameInstanceInvalidatesOpaqueRegion() {
        LineTo lineTo;
        Path p = new Path(
                new MoveTo(10, 20),
                lineTo = new LineTo(100, 100),
                new ClosePath()
        );

        NGRegion r = new NGRegion();
        r.updateShape(p, true, true, true);
        r.getOpaqueRegion(); // Forces to validate the opaque region
        assertFalse(NGNodeShim.isOpaqueRegionInvalid(r)); // sanity check
        lineTo.setX(200);
        r.updateShape(p, true, true, true);
        assertTrue(NGNodeShim.isOpaqueRegionInvalid(r));
    }

    @Test
    public void setSizeInvalidatesOpaqueRegion() {
        NGRegion r = new NGRegion();
        r.getOpaqueRegion(); // Forces to validate the opaque region
        assertFalse(NGNodeShim.isOpaqueRegionInvalid(r)); // sanity check
        r.setSize(100, 100);
        assertTrue(NGNodeShim.isOpaqueRegionInvalid(r));
    }

    // Note: These tests are using a Region and doing a sync because it was found that
    // doing the check directly on the updateBackground method itself gave incorrect
    // results, but doing so via Region's sync worked correctly (because every time a
    // background is changed on the Region, setOpaqueInsets is called which invalidates
    // the opaque region).

    @Test
    public void updateBackgroundWithSameSizeButTransparentFillInvalidatesOpaqueInsets() {
        Region r = new Region();
        NGRegion peer = NodeHelper.getPeer(r);
        r.setBackground(new Background(new BackgroundFill(Color.RED, null, null)));
        NodeHelper.updatePeer(r);
        peer.getOpaqueRegion(); // Forces to validate the opaque region
        assertFalse(NGNodeShim.isOpaqueRegionInvalid(peer)); // sanity check
        r.setBackground(new Background(new BackgroundFill(Color.TRANSPARENT, null, null)));
        NodeHelper.updatePeer(r);
        assertTrue(NGNodeShim.isOpaqueRegionInvalid(peer));
    }

    @Test
    public void updateBackgroundWithDifferentSizeBackgroundInvalidatesOpaqueInsets() {
        Region r = new Region();
        NGRegion peer = NodeHelper.getPeer(r);
        r.setBackground(new Background(new BackgroundFill(Color.RED, null, null)));
        NodeHelper.updatePeer(r);
        peer.getOpaqueRegion(); // Forces to validate the opaque region
        assertFalse(NGNodeShim.isOpaqueRegionInvalid(peer)); // sanity check
        r.setBackground(new Background(new BackgroundFill(Color.TRANSPARENT, null, new Insets(10))));
        NodeHelper.updatePeer(r);
        assertTrue(NGNodeShim.isOpaqueRegionInvalid(peer));
    }

    @Test
    public void updateBackgroundWithDifferentSizeBackgroundInvalidatesOpaqueInsets2() {
        Region r = new Region();
        NGRegion peer = NodeHelper.getPeer(r);
        r.setBackground(new Background(new BackgroundFill(Color.RED, null, null)));
        NodeHelper.updatePeer(r);
        peer.getOpaqueRegion(); // Forces to validate the opaque region
        assertFalse(NGNodeShim.isOpaqueRegionInvalid(peer)); // sanity check
        r.setBackground(new Background(new BackgroundFill(Color.RED, null, new Insets(10))));
        NodeHelper.updatePeer(r);
        assertTrue(NGNodeShim.isOpaqueRegionInvalid(peer));
    }

    @Test
    public void updateBackgroundWithDifferentSizeBackgroundInvalidatesOpaqueInsets3() {
        Region r = new Region();
        NGRegion peer = NodeHelper.getPeer(r);
        r.setBackground(new Background(new BackgroundFill(Color.RED, null, null)));
        NodeHelper.updatePeer(r);
        peer.getOpaqueRegion(); // Forces to validate the opaque region
        assertFalse(NGNodeShim.isOpaqueRegionInvalid(peer)); // sanity check
        r.setBackground(new Background(new BackgroundFill(Color.RED, null, new Insets(-10))));
        NodeHelper.updatePeer(r);
        assertTrue(NGNodeShim.isOpaqueRegionInvalid(peer));
    }

    @Test
    public void fillWithRadiiEqualPerEdgeIsFilledAsRoundRects() {
        assertEquals(List.of("fillRoundRect 0 0 100 20", "fillRoundRect 0 38 100 12", "fillRect 0 10 100 34"),
                renderFill(Color.RED, new CornerRadii(10, 10, 6, 6, false)));
        assertEquals(List.of("fillRoundRect 0 0 20 50", "fillRoundRect 88 0 12 50", "fillRect 10 0 84 50"),
                renderFill(Color.RED, new CornerRadii(10, 6, 6, 10, false)));
    }

    @Test
    public void fillWithRadiiUnequalPerEdgeIsFilledAsPath() {
        assertEquals(List.of("fill"), renderFill(Color.RED, new CornerRadii(10, 6, 10, 6, false)));
    }

    @Test
    public void translucentFillWithRadiiEqualPerEdgeIsFilledAsPath() {
        assertEquals(List.of("fill"), renderFill(Color.RED.deriveColor(0, 1, 1, 0.5), new CornerRadii(10, 10, 6, 6, false)));
    }

    @Test
    public void fillWithRadiiEqualPerEdgeUnderExtraAlphaIsFilledAsPath() {
        assertEquals(List.of("fill"), renderFill(Color.RED, new CornerRadii(10, 10, 6, 6, false), 0.5f));
    }

    @Test
    public void fillWithRadiiEqualPerEdgeAtFractionalSeamIsFilledAsPath() {
        assertEquals(List.of("fill"), renderFill(Color.RED, new CornerRadii(10.5, 10.5, 6, 6, false), 1f));
    }

    @Test
    public void shapeUnderUniformScaleIsDrawnFromCacheAtThatScale() {
        assertEquals(List.of("drawTexture 21 42", "drawTexture 21 42"), renderShapeTwice(BaseTransform.getScaleInstance(2, 2)));
    }

    @Test
    public void shapeUnderRotationIsFilled() {
        assertEquals(List.of("fill", "fill"), renderShapeTwice(BaseTransform.getRotateInstance(Math.PI / 4, 0, 0)));
    }

    private static List<String> renderShapeTwice(BaseTransform tx) {
        Region r = new Region();
        r.setShape(new Path(new MoveTo(0, 0), new LineTo(21, 0), new LineTo(10, 21), new ClosePath()));
        r.setBackground(new Background(new BackgroundFill(Color.RED, null, null)));
        r.resize(21, 21);
        NodeHelper.updatePeer(r);
        List<String> calls = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            TestGraphics g = new TestGraphics(100, 100) {
                @Override
                public void drawTexture(Texture tex, float dx1, float dy1, float dx2, float dy2,
                                        float sx1, float sy1, float sx2, float sy2) {
                    calls.add("drawTexture " + (int) (dx2 - dx1) + " " + (int) (sx2 - sx1));
                }

                @Override
                public void fill(Shape shape) {
                    calls.add("fill");
                }
            };
            g.setTransform(tx);
            NodeHelper.<NGRegion>getPeer(r).render(g);
        }
        return calls;
    }

    private static List<String> renderFill(Color color, CornerRadii radii) {
        return renderFill(color, radii, 1f);
    }

    private static List<String> renderFill(Color color, CornerRadii radii, float extraAlpha) {
        Region r = new Region();
        r.setBackground(new Background(new BackgroundFill(color, radii, null)));
        r.resize(100, 50);
        NodeHelper.updatePeer(r);
        List<String> calls = new ArrayList<>();
        TestGraphics g = new TestGraphics(100, 50) {
            @Override
            public void fillRect(float x, float y, float width, float height) {
                calls.add("fillRect " + (int) x + " " + (int) y + " " + (int) width + " " + (int) height);
            }

            @Override
            public void fillRoundRect(float x, float y, float width, float height, float arcw, float arch) {
                calls.add("fillRoundRect " + (int) x + " " + (int) y + " " + (int) width + " " + (int) height);
            }

            @Override
            public void fill(Shape shape) {
                calls.add("fill");
            }
        };
        g.setExtraAlpha(extraAlpha);
        NodeHelper.<NGRegion>getPeer(r).render(g);
        return calls;
    }
}
