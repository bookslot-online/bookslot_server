package com.panasiuk.pidkati.controller.admin;

import com.panasiuk.pidkati.config.WebMvcSliceTestConfig;
import com.panasiuk.pidkati.dto.admin.AdminFieldSpec;
import com.panasiuk.pidkati.service.admin.FieldSpecBuilder;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.DynamicTest.dynamicTest;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AdminEntitiesRestController.class)
@Import(WebMvcSliceTestConfig.class)
@WithMockUser(roles = "ADMIN")
class AdminEntitiesRestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FieldSpecBuilder fieldSpecBuilder;

    @TestFactory
    Stream<DynamicTest> testGetAdminEntities() {
        return Stream.of(
            dynamicTest("Return list of admin entities", () -> {
                AdminFieldSpec spec = new AdminFieldSpec();
                spec.setName("field");
                spec.setType("type");
                spec.setRequired(false);
                when(fieldSpecBuilder.fromClass(any(Class.class))).thenReturn(List.of(spec));

                mockMvc.perform(get("/api/v1/admin/get-entities"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isArray())
                    .andExpect(jsonPath("$.length()").value(3));
            }),
            dynamicTest("Include all required entity types", () -> {
                when(fieldSpecBuilder.fromClass(any(Class.class))).thenReturn(List.of());

                mockMvc.perform(get("/api/v1/admin/get-entities"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].className").exists())
                    .andExpect(jsonPath("$[0].apiPrefix").exists())
                    .andExpect(jsonPath("$[0].fields").exists());
            })
        );
    }
}

