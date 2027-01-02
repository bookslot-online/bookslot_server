package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.model.bookslot.HeroSlideLayout;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BookslotHeroSlideLayoutsTest {

    @Test
    void align_padsContainCenterAndClampsFocus() {
        List<HeroSlideLayout> aligned = BookslotHeroSlideLayouts.align(
                List.of("a.jpg", "b.jpg"),
                List.of(new HeroSlideLayout().setFit("cover").setFocusX(140.0).setFocusY(-4.0))
        );
        assertEquals(2, aligned.size());
        assertEquals("cover", aligned.get(0).getFit());
        assertEquals(100.0, aligned.get(0).getFocusX());
        assertEquals(0.0, aligned.get(0).getFocusY());
        assertEquals("contain", aligned.get(1).getFit());
        assertEquals(50.0, aligned.get(1).getFocusX());
        assertEquals(50.0, aligned.get(1).getFocusY());
    }

    @Test
    void remapByPath_keepsCropWithThePhoto() {
        List<HeroSlideLayout> remapped = BookslotHeroSlideLayouts.remapByPath(
                List.of("a.jpg", "b.jpg"),
                List.of(
                        new HeroSlideLayout().setFit("cover").setFocusX(20.0).setFocusY(80.0),
                        new HeroSlideLayout().setFit("contain").setFocusX(50.0).setFocusY(50.0)
                ),
                List.of("b.jpg", "a.jpg")
        );
        assertEquals("contain", remapped.get(0).getFit());
        assertEquals("cover", remapped.get(1).getFit());
        assertEquals(20.0, remapped.get(1).getFocusX());
        assertEquals(80.0, remapped.get(1).getFocusY());
    }
}
