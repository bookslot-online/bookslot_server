package com.panasiuk.pidkati.common.velocity;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

import java.util.Map;

@Validated
public interface TemplatingService {

	/**
	 * Merges given String template with given model
	 * Log name must be provided and serves for purposes of identification of the output to the log
	 */
	@NotNull String merge(@NotBlank String template, @NotNull Map<String, Object> model, @NotBlank String logName);

}