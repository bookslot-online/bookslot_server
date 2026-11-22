package com.panasiuk.pidkati.service.bookslot.i18n;

import java.util.List;
import java.util.Map;

public interface OwnerCopyTranslator {

    Map<String, Map<String, String>> translate(String sourceLocale, String salonName, List<TranslationField> fields);
}
