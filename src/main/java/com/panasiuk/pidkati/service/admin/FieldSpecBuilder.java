package com.panasiuk.pidkati.service.admin;

import com.panasiuk.pidkati.dto.admin.AdminFieldSpec;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * @author Denys Panasiuk, denys.panasiuk@media-sol.com, MEDIA SOLUTIONS
 */
@Validated
public interface FieldSpecBuilder {

    @NotNull List<AdminFieldSpec> fromClass(@NotNull Class<?> entityClass);

}
