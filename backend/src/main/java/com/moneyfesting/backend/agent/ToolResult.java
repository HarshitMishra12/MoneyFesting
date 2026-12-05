package com.moneyfesting.backend.agent;

import java.util.Map;

/** What a tool returns: data for the model, a one-line summary for the UI, optional trade proposal. */
public record ToolResult(Object data, String summary, Map<String, Object> proposal) {

    public static ToolResult of(Object data, String summary) {
        return new ToolResult(data, summary, null);
    }
}
