package com.panasiuk.pidkati.common.velocity;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

@SpringBootTest
class TemplatingServiceImplTest {

    @Autowired
    private TemplatingServiceImpl templatingService;

    @TestFactory
    Stream<DynamicTest> testMerge() {
        return Stream.of(
            dynamicTest("Merge template with simple variables", () -> {
                String template = "Hello $name, you have $count messages";
                Map<String, Object> model = new HashMap<>();
                model.put("name", "John");
                model.put("count", 5);
                
                String result = templatingService.merge(template, model, "test-template");
                
                assertNotNull(result);
                assertTrue(result.contains("John"));
            }),
            dynamicTest("Merge template with complex model", () -> {
                String template = "User: $user.name, Email: $user.email";
                Map<String, Object> model = new HashMap<>();
                Map<String, Object> user = new HashMap<>();
                user.put("name", "Jane");
                user.put("email", "jane@example.com");
                model.put("user", user);
                
                String result = templatingService.merge(template, model, "test-template");
                
                assertNotNull(result);
            }),
            dynamicTest("Handle empty model", () -> {
                String template = "Static content";
                Map<String, Object> model = new HashMap<>();
                
                String result = templatingService.merge(template, model, "test-template");
                
                assertNotNull(result);
                assertEquals("Static content", result);
            }),
            dynamicTest("Handle template with no variables", () -> {
                String template = "This is a static template";
                Map<String, Object> model = new HashMap<>();
                
                String result = templatingService.merge(template, model, "test-template");
                
                assertEquals("This is a static template", result);
            })
        );
    }
}

