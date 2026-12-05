package com.moneyfesting.backend.agent;

/** Sink for the live "agent is thinking" events that are streamed to the browser. */
public interface AgentEmitter {

    /** Event names: mode, thought, step, proposal, message, error. */
    void event(String name, Object data);
}
