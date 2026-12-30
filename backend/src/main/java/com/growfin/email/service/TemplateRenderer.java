
package com.growfin.email.service;

import org.springframework.stereotype.Service;
import com.growfin.email.exception.InvalidInputException;

import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class TemplateRenderer {

    private static final Pattern PLACEHOLDER_PATTERN =
            Pattern.compile("\\{\\{\\s*([a-zA-Z0-9_.-]+)\\s*}}");

    public Set<String> detectPlaceholders(String content) {

        Set<String> placeholders = new TreeSet<>();

        Matcher matcher = PLACEHOLDER_PATTERN.matcher(content);

        while (matcher.find()) {
            placeholders.add(matcher.group(1));
        }

        return placeholders;
    }

    public String render(
            String content,
            Map<String, Object> variables) {

        if (variables == null) {
            throw new InvalidInputException(
                    "Template variables cannot be null");
        }

        Set<String> placeholders = detectPlaceholders(content);
        Set<String> missingVariables = new TreeSet<>();

        for (String placeholder : placeholders) {
            if (!variables.containsKey(placeholder)
                    || variables.get(placeholder) == null) {
                missingVariables.add(placeholder);
            }
        }

        if (!missingVariables.isEmpty()) {
            throw new InvalidInputException(
                    "Missing template variables: " + missingVariables);
        }

        Matcher matcher = PLACEHOLDER_PATTERN.matcher(content);
        StringBuffer result = new StringBuffer();

        while (matcher.find()) {
            String value = String.valueOf(
                    variables.get(matcher.group(1)));

            matcher.appendReplacement(
                    result,
                    Matcher.quoteReplacement(escapeHtml(value))
            );
        }

        matcher.appendTail(result);

        return result.toString();
    }

    private String escapeHtml(String value) {

        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#x27;");
    }
}
