package com.panasiuk.pidkati.common.velocity;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.collections4.ListUtils;
import org.apache.commons.collections4.MapUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.velocity.VelocityContext;
import org.apache.velocity.app.VelocityEngine;
import org.apache.velocity.tools.ToolContext;
import org.apache.velocity.tools.ToolManager;
import org.apache.velocity.tools.ToolboxFactory;
import org.apache.velocity.tools.config.ConfigurationUtils;
import org.springframework.validation.annotation.Validated;

import java.io.StringWriter;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;

@Validated
public class VelocityHelper {

    private final VelocityEngine velocity;
    private final ToolContext tools;

    public VelocityHelper(VelocityEngine velocity) {
        this.velocity = velocity;
        ToolboxFactory factory = new ToolboxFactory();
        factory.configure(ConfigurationUtils.getDefaultTools());
        ToolManager manager = new ToolManager();
        manager.setToolboxFactory(factory);
        this.tools = manager.createContext();
    }

    public String merge(@NotBlank String template, @NotNull Map<String, Object> context, @NotBlank String logName) {
        return this.doMerge(context, (vc, out) -> this.velocity.evaluate(vc, out, logName, template));
    }

    private String doMerge(Map<String, Object> context, BiFunction<VelocityContext, StringWriter, Boolean> f) {
        Map<String, Object> ctx = new HashMap<>(context);
        ctx.put("String", String.class);
        ctx.put("Math", Math.class);
        ctx.put("LocalDate", LocalDate.class);
        ctx.put("LocalDateTime", LocalDateTime.class);
        ctx.put("StringUtils", StringUtils.class);
        ctx.put("CollectionUtils", CollectionUtils.class);
        ctx.put("ListUtils", ListUtils.class);
        ctx.put("MapUtils", MapUtils.class);
        VelocityContext vc = new VelocityContext(this.tools);
        Objects.requireNonNull(vc);
        ctx.forEach(vc::put);
        StringWriter out = new StringWriter();
        f.apply(vc, out);
        return out.toString();
    }

}