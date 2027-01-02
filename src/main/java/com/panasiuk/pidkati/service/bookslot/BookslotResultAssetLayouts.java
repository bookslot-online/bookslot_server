package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.model.bookslot.HeroSlideLayout;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Per-path focal/crop for service result photos (same shape as hero slides, cover-first defaults). */
public final class BookslotResultAssetLayouts {

    public static final String FIT_COVER = "cover";
    public static final double DEFAULT_FOCUS = 50.0;

    private BookslotResultAssetLayouts() {
    }

    public static HeroSlideLayout defaults() {
        return new HeroSlideLayout()
                .setFit(FIT_COVER)
                .setFocusX(DEFAULT_FOCUS)
                .setFocusY(DEFAULT_FOCUS)
                .setScale(BookslotHeroSlideLayouts.DEFAULT_SCALE);
    }

    public static String sanitizeFit(String raw) {
        return FIT_COVER;
    }

    public static HeroSlideLayout sanitize(HeroSlideLayout raw) {
        if (raw == null) {
            return defaults();
        }
        return new HeroSlideLayout()
                .setFit(sanitizeFit(raw.getFit()))
                .setFocusX(BookslotHeroTextStyle.sanitizeCopyPercent(raw.getFocusX(), DEFAULT_FOCUS))
                .setFocusY(BookslotHeroTextStyle.sanitizeCopyPercent(raw.getFocusY(), DEFAULT_FOCUS))
                .setScale(BookslotHeroSlideLayouts.sanitizeScale(raw.getScale()));
    }

    public static List<HeroSlideLayout> align(List<String> paths, List<HeroSlideLayout> layouts) {
        int count = paths == null ? 0 : paths.size();
        List<HeroSlideLayout> source = layouts == null ? List.of() : layouts;
        List<HeroSlideLayout> aligned = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            aligned.add(sanitize(i < source.size() ? source.get(i) : null));
        }
        return aligned;
    }

    public static List<HeroSlideLayout> remapByPath(
            List<String> oldPaths,
            List<HeroSlideLayout> oldLayouts,
            List<String> newPaths
    ) {
        List<String> from = oldPaths == null ? List.of() : oldPaths;
        List<HeroSlideLayout> layouts = oldLayouts == null ? List.of() : oldLayouts;
        List<String> to = newPaths == null ? List.of() : newPaths;
        Set<Integer> used = new HashSet<>();
        List<HeroSlideLayout> remapped = new ArrayList<>(to.size());
        for (String path : to) {
            int index = -1;
            for (int i = 0; i < from.size(); i++) {
                if (!used.contains(i) && path.equals(from.get(i))) {
                    index = i;
                    break;
                }
            }
            if (index < 0) {
                remapped.add(defaults());
            } else {
                used.add(index);
                remapped.add(sanitize(index < layouts.size() ? layouts.get(index) : null));
            }
        }
        return remapped;
    }
}