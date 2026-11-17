package com.panasiuk.pidkati.service.admin.impl;

import com.panasiuk.pidkati.common.annotations.HiddenFeature;
import com.panasiuk.pidkati.common.annotations.LongStringFeature;
import com.panasiuk.pidkati.dto.admin.AdminFieldSpec;
import com.panasiuk.pidkati.service.admin.FieldSpecBuilder;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.annotation.Id;
import org.springframework.stereotype.Service;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class FieldSpecBuilderImpl implements FieldSpecBuilder {

    @Override
    public List<AdminFieldSpec> fromClass(Class<?> entityClass) {
        List<AdminFieldSpec> specs = new ArrayList<>();

        for (Field f : getAllFields(entityClass)) {
            f.setAccessible(true);

            String name = f.getName();
            String label = humanize(name);
            String type = mapType(f.getType());

            boolean primary = f.isAnnotationPresent(Id.class);
            boolean required = isRequired(f);
            boolean longStringFeature = f.isAnnotationPresent(LongStringFeature.class);
            boolean readOnly = primary; // id is read-only by default
            boolean hidden = primary || f.isAnnotationPresent(HiddenFeature.class);

            AdminFieldSpec spec = new AdminFieldSpec()
                    .setName(name)
                    .setLabel(label)
                    .setType(type)
                    .setRequired(required)
                    .setPrimary(primary)
                    .setReadOnly(readOnly)
                    .setLongStringFeature(longStringFeature)
                    .setHidden(hidden);

            if (f.getType().isEnum()) {
                @SuppressWarnings("unchecked")
                Class<? extends Enum<?>> enumType = (Class<? extends Enum<?>>) f.getType();
                List<String> options = Arrays.stream(enumType.getEnumConstants())
                        .map(Enum::name)
                        .collect(Collectors.toList());
                spec.setEnumOptions(options);
            }

            Min min = f.getAnnotation(Min.class);
            if (min != null) {
                spec.setMin(min.value());
            }

            specs.add(spec);
        }

        specs.sort(Comparator.comparing(AdminFieldSpec::isPrimary).reversed());

        return specs;
    }

    private boolean isRequired(Field f) {
        if (f.isAnnotationPresent(NotNull.class)) return true;
        if (f.isAnnotationPresent(NotEmpty.class)) return true;
        if (f.isAnnotationPresent(NotBlank.class)) return true;
        Min min = f.getAnnotation(Min.class);
        return min != null && min.value() >= 1; // treat Min(1) as required
    }

    private String mapType(Class<?> t) {
        if (t == String.class) return "string";
        if (t == Boolean.class || t == boolean.class) return "boolean";
        if (Number.class.isAssignableFrom(t)
                || t == int.class || t == long.class || t == double.class || t == float.class
                || t == short.class || t == byte.class
                || t == BigDecimal.class || t == BigInteger.class) return "number";
        if (t.isEnum()) return "enum";
        if (Map.class.isAssignableFrom(t) || Collection.class.isAssignableFrom(t)) return "json";
        if (t.getName().startsWith("java.time.")) return "string";
        Package p = t.getPackage();
        if (p != null && p.getName().startsWith("com.panasiuk.pidkati.model.")) {
            return "json";
        }
        // You could add @Lob or length>… to decide between string/text
        return "string";
    }

    private List<Field> getAllFields(Class<?> type) {
        List<Field> fields = new ArrayList<>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            fields.addAll(Arrays.asList(c.getDeclaredFields()));
        }
        return fields;
    }

    private String humanize(String name) {
        // "systemMessageTemplate" -> "System message template"
        String spaced = name.replaceAll("([A-Z])", " $1").trim().toLowerCase();
        return spaced.substring(0, 1).toUpperCase() + spaced.substring(1);
    }
}