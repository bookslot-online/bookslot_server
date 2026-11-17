package com.panasiuk.pidkati.common.velocity;

import jakarta.annotation.PostConstruct;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.apache.velocity.app.VelocityEngine;
import org.apache.velocity.runtime.RuntimeConstants;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

@Service
public class TemplatingServiceImpl implements TemplatingService {

	private static final String LOADER_NAME = "database";

	private VelocityHelper vh;

	@PostConstruct
	public void init() {
		VelocityEngine e = new VelocityEngine();
		Properties p = new Properties();
		p.setProperty(RuntimeConstants.VM_LIBRARY, "");
		p.setProperty(LOADER_NAME + ".resource.loader.cache", "true");
		p.setProperty(LOADER_NAME + ".resource.loader.modificationCheckInterval", "10");
		e.init(p);
		vh = new VelocityHelper(e);
	}

	@Override
	public @NotNull String merge(@NotBlank String template, @NotNull Map<String, Object> model, @NotBlank String logName) {
		return vh.merge(template, getContext(model), logName);
	}

	private Map<String, Object> getContext(Map<String, Object> model) {
		Map<String, Object> context = new HashMap<>(); //aditionalTools
		context.putAll(model);
		return context;
	}

}