package com.panasiuk.pidkati.dto.admin;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;
import java.util.Map;

/**
 * @author Denys Panasiuk, denys.panasiuk@media-sol.com, MEDIA SOLUTIONS
 */
@Data
@AllArgsConstructor
@Accessors(chain = true)
public class AdminEntityDTO {

    private String className;

    private String apiPrefix;

    private List<AdminFieldSpec> fields;

    private Map<String, Object> parameters;

}
