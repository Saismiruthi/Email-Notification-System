
package com.growfin.email.service;

import com.growfin.email.exception.InvalidInputException;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TemplateRendererTest {

    private final TemplateRenderer renderer = new TemplateRenderer();

    @Test
    void shouldDetectPlaceholders() {
        String content = "Hello {{name}}, your order {{orderId}} is ready.";

        Set<String> result = renderer.detectPlaceholders(content);

        assertEquals(Set.of("name", "orderId"), result);
    }

    @Test
    void shouldRenderTemplateWithVariables() {
        String content = "Hello {{name}}, welcome!";
        Map<String, Object> variables = Map.of("name", "Saais");

        String result = renderer.render(content, variables);

        assertEquals("Hello Saais, welcome!", result);
    }

    @Test
    void shouldEscapeHtmlInVariableValues() {
        String content = "Hello {{name}}";
        Map<String, Object> variables =
                Map.of("name", "<script>alert('test')</script>");

        String result = renderer.render(content, variables);

        assertEquals(
                "Hello &lt;script&gt;alert(&#x27;test&#x27;)&lt;/script&gt;",
                result
        );
    }

    @Test
    void shouldRejectMissingVariables() {
        String content = "Hello {{name}}, order {{orderId}}";
        Map<String, Object> variables = Map.of("name", "Saais");

        InvalidInputException exception = assertThrows(
                InvalidInputException.class,
                () -> renderer.render(content, variables)
        );

        assertTrue(exception.getMessage().contains("orderId"));
    }

    @Test
    void shouldRejectNullVariables() {
        String content = "Hello {{name}}";

        InvalidInputException exception = assertThrows(
                InvalidInputException.class,
                () -> renderer.render(content, null)
        );
    }
}
