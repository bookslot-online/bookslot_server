package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.model.bookslot.HeroSlideLayout;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BookslotResultAssetLayoutsTest {

    @Test
    void align_defaultsToCover() {
        List<HeroSlideLayout> aligned = BookslotResultAssetLayouts.align(List.of("a.jpg"), null);
        assertEquals("cover", aligned.get(0).getFit());
        assertEquals(50.0, aligned.get(0).getFocusX());
        assertEquals(1.0, aligned.get(0).getScale());
    }

    @Test
    void sanitize_keepsCoverZoom() {
        HeroSlideLayout zoomed = BookslotResultAssetLayouts.sanitize(
                new HeroSlideLayout().setFit("cover").setFocusX(20.0).setFocusY(80.0).setScale(2.4)
        );
        assertEquals(2.4, zoomed.getScale());
        assertEquals(20.0, zoomed.getFocusX());
    }

    @Test
    void remapByPath_preservesLayoutWhenPathsReorder() {
        List<HeroSlideLayout> remapped = BookslotResultAssetLayouts.remapByPath(
                List.of("a.jpg", "b.jpg"),
                List.of(
                        new HeroSlideLayout().setFit("cover").setFocusX(20.0).setFocusY(80.0),
                        new HeroSlideLayout().setFit("contain").setFocusX(50.0).setFocusY(50.0)
                ),
                List.of("b.jpg", "a.jpg")
        );
        assertEquals("cover", remapped.get(0).getFit());
        assertEquals("cover", remapped.get(1).getFit());
        assertEquals(20.0, remapped.get(1).getFocusX());
    }
}