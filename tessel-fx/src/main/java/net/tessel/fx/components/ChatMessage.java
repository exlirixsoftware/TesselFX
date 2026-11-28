package net.tessel.fx.components;

import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

/**
 * One message of a {@link ChatView} conversation. The text can be appended to after construction, so a reply that
 * streams in token by token keeps updating any {@link ChatView} that shows it.
 *
 * <pre>{@code
 * ChatMessage reply = new ChatMessage(ChatMessage.Role.AGENT, "");
 * chat.getMessages().add(reply);
 * reply.appendText("Sure, ");
 * reply.appendText("here you go.");
 * }</pre>
 */
public class ChatMessage {

    /** Who a message is from. */
    public enum Role {
        /** The person using the app. */
        USER,
        /** The AI agent. */
        AGENT,
        /** A system notice (e.g. "Connected"), shown centered without a bubble. */
        SYSTEM
    }

    private final Role role;
    private final StringProperty text = new SimpleStringProperty("");

    public ChatMessage(Role role, String text) {
        this.role = role == null ? Role.AGENT : role;
        this.text.set(text == null ? "" : text);
    }

    public final Role getRole() {
        return role;
    }

    public final String getText() {
        return text.get();
    }

    public final void setText(String text) {
        this.text.set(text == null ? "" : text);
    }

    public final StringProperty textProperty() {
        return text;
    }

    /** Appends to the text; use this to grow a reply as it streams in from the agent. */
    public final void appendText(String delta) {
        if (delta != null && !delta.isEmpty()) {
            text.set(text.get() + delta);
        }
    }
}
