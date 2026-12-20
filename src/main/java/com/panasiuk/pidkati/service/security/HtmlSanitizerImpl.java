package com.panasiuk.pidkati.service.security;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Entities;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

@Component
public class HtmlSanitizerImpl implements HtmlSanitizer {

    /** Same tags as bookslot_ui `lib/bookslot/richText.ts`. Relative hrefs are kept via walker. */
    private static final Safelist OWNER_HTML = Safelist.none()
            .addTags("p", "br", "strong", "b", "em", "i", "u", "ul", "ol", "li", "h2", "h3", "a")
            .addAttributes("a", "href", "rel", "target")
            .addProtocols("a", "href", "http", "https", "mailto", "tel")
            .preserveRelativeLinks(true);

    @Override
    public String sanitizeOwnerHtml(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        Document doc = Jsoup.parseBodyFragment(html);
        doc.outputSettings()
                .prettyPrint(false)
                .escapeMode(Entities.EscapeMode.xhtml);
        doc.select("script,style").remove();
        for (Element el : new ArrayList<>(doc.body().getAllElements())) {
            if (el.equals(doc.body())) {
                continue;
            }
            String tag = el.normalName();
            if (!OWNER_HTML.isSafeTag(tag)) {
                el.unwrap();
                continue;
            }
            String href = "a".equals(tag) ? el.attr("href") : null;
            el.clearAttributes();
            if ("a".equals(tag)) {
                String safe = safeHref(href);
                if (safe != null) {
                    el.attr("href", safe);
                    el.attr("rel", "noreferrer noopener");
                    el.attr("target", "_blank");
                }
            }
        }
        return doc.body().html().trim();
    }

    @Override
    public Map<String, String> sanitizeOwnerHtmlMap(Map<String, String> byLocale) {
        Map<String, String> out = new LinkedHashMap<>();
        if (byLocale == null) {
            return out;
        }
        byLocale.forEach((locale, value) -> {
            if (locale != null) {
                out.put(locale, sanitizeOwnerHtml(value));
            }
        });
        return out;
    }

    static String safeHref(String raw) {
        if (raw == null) {
            return null;
        }
        String href = raw.trim();
        if (href.isEmpty()) {
            return null;
        }
        String lower = href.toLowerCase(Locale.ROOT);
        if (lower.startsWith("https:") || lower.startsWith("http:")
                || lower.startsWith("mailto:") || lower.startsWith("tel:")) {
            return href;
        }
        if (href.startsWith("/") && !href.startsWith("//")) {
            return href;
        }
        return null;
    }
}
