package net.tessel.fx.components;

import java.util.function.Consumer;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.util.Duration;
import net.tessel.fx.ButtonStyle;
import net.tessel.fx.Tessel;
import net.tessel.fx.icons.Icon;
import net.tessel.fx.icons.Symbol;

/**
 * A chat panel: a scrolling list of {@link ChatMessage} bubbles plus an input bar with a send button. Meant to be
 * wired up to an AI agent embedded in your application.
 *
 * <p>Sending adds the person's own message for you, so a handler only needs to forward the text to the agent and,
 * once the reply is ready (or as it streams in), add or update a {@link ChatMessage} of its own:
 *
 * <pre>{@code
 * ChatView chat = new ChatView();
 * chat.setOnSend(text -> {
 *     ChatMessage reply = new ChatMessage(ChatMessage.Role.AGENT, "");
 *     chat.getMessages().add(reply);
 *     chat.setAgentTyping(true);
 *     myAgent.streamReply(text,
 *             delta -> Platform.runLater(() -> reply.appendText(delta)),
 *             () -> Platform.runLater(() -> chat.setAgentTyping(false)));
 * });
 * }</pre>
 *
 * The view scrolls to the newest message automatically, unless the person has scrolled up to read earlier ones.
 */
public class ChatView extends BorderPane {

    private final ObservableList<ChatMessage> messages = FXCollections.observableArrayList();
    private final ObjectProperty<Consumer<String>> onSend = new SimpleObjectProperty<>();
    private final BooleanProperty agentTyping = new SimpleBooleanProperty(false);
    private final StringProperty placeholderText = new SimpleStringProperty("Start the conversation.");
    private final StringProperty promptText = new SimpleStringProperty("Message...");

    private final VBox messageBox = new VBox(10);
    private final ScrollPane scroll = new ScrollPane(messageBox);
    private final Label placeholder = new Label();
    private final TextArea input = new TextArea();
    private final Button sendButton = Tessel.style(new Button(), ButtonStyle.ACCENT);
    private final TypingIndicator typing = new TypingIndicator();

    private boolean stickToBottom = true;

    public ChatView() {
        getStyleClass().add("tsl-chat-view");

        messageBox.getStyleClass().add("tsl-chat-messages");
        messageBox.setFillWidth(true);

        scroll.setContent(messageBox);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("tsl-chat-scroll");
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.vvalueProperty().addListener((o, a, b) -> stickToBottom = isNearBottom());

        placeholder.getStyleClass().add("tsl-chat-placeholder");
        placeholder.textProperty().bind(placeholderText);
        placeholder.visibleProperty().bind(Bindings.isEmpty(messages));
        scroll.visibleProperty().bind(placeholder.visibleProperty().not());

        StackPane center = new StackPane(placeholder, scroll);
        setCenter(center);
        setBottom(buildInputBar());

        messages.addListener((ListChangeListener<ChatMessage>) c -> {
            rebuildRows();
            scrollToBottomIfSticking();
        });
        agentTyping.addListener((o, a, b) -> {
            typing.setAnimating(b);
            rebuildRows();
            scrollToBottomIfSticking();
        });
    }

    // ------------------------------------------------------------------ building

    private Node buildInputBar() {
        input.getStyleClass().add("tsl-chat-input");
        input.setWrapText(true);
        input.promptTextProperty().bind(promptText);
        input.setPrefRowCount(1);
        input.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ENTER && !e.isShiftDown()) {
                e.consume();
                send();
            }
        });

        sendButton.setGraphic(new Icon(Symbol.SEND, 16));
        sendButton.getStyleClass().add("tsl-chat-send");
        sendButton.setDisable(true);
        sendButton.setOnAction(e -> send());
        input.textProperty().addListener((o, a, b) -> {
            sendButton.setDisable(b.isBlank());
            autoGrow();
        });

        HBox bar = new HBox(8, input, sendButton);
        bar.getStyleClass().add("tsl-chat-input-bar");
        bar.setAlignment(Pos.BOTTOM_RIGHT);
        HBox.setHgrow(input, Priority.ALWAYS);
        return bar;
    }

    private void autoGrow() {
        long lines = input.getText().chars().filter(c -> c == '\n').count() + 1;
        input.setPrefRowCount((int) Math.max(1, Math.min(6, lines)));
    }

    private void send() {
        String text = input.getText().strip();
        if (text.isEmpty()) {
            return;
        }
        input.clear();
        messages.add(new ChatMessage(ChatMessage.Role.USER, text));
        Consumer<String> handler = onSend.get();
        if (handler != null) {
            handler.accept(text);
        }
    }

    private void rebuildRows() {
        messageBox.getChildren().clear();
        for (ChatMessage m : messages) {
            messageBox.getChildren().add(row(m));
        }
        if (agentTyping.get()) {
            messageBox.getChildren().add(typing);
        }
    }

    private Node row(ChatMessage m) {
        if (m.getRole() == ChatMessage.Role.SYSTEM) {
            Label l = new Label();
            l.textProperty().bind(m.textProperty());
            l.getStyleClass().add("tsl-chat-system");
            l.setWrapText(true);
            HBox box = new HBox(l);
            box.setAlignment(Pos.CENTER);
            return box;
        }
        boolean user = m.getRole() == ChatMessage.Role.USER;
        Label bubble = new Label();
        bubble.textProperty().bind(m.textProperty());
        bubble.setWrapText(true);
        bubble.getStyleClass().addAll("tsl-chat-bubble", user ? "tsl-chat-user" : "tsl-chat-agent");
        bubble.maxWidthProperty().bind(widthProperty().multiply(0.72));
        HBox box = new HBox(bubble);
        box.setAlignment(user ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        return box;
    }

    private boolean isNearBottom() {
        return scroll.getVvalue() >= scroll.getVmax() - 0.02;
    }

    private void scrollToBottomIfSticking() {
        if (stickToBottom) {
            Platform.runLater(() -> scroll.setVvalue(scroll.getVmax()));
        }
    }

    // ------------------------------------------------------------------ typing indicator

    /** Three pulsing dots, shown as the last row while {@link #agentTypingProperty()} is true. */
    private static final class TypingIndicator extends HBox {
        private final Timeline timeline = new Timeline();

        TypingIndicator() {
            super(5);
            getStyleClass().add("tsl-chat-typing");
            setAlignment(Pos.CENTER_LEFT);
            Circle[] dots = {new Circle(3), new Circle(3), new Circle(3)};
            for (Circle d : dots) {
                d.getStyleClass().add("tsl-chat-typing-dot");
                getChildren().add(d);
            }
            for (int i = 0; i < dots.length; i++) {
                double delay = i * 0.15;
                timeline.getKeyFrames().addAll(
                        new KeyFrame(Duration.seconds(delay), new KeyValue(dots[i].opacityProperty(), 0.25, Interpolator.EASE_BOTH)),
                        new KeyFrame(Duration.seconds(delay + 0.3), new KeyValue(dots[i].opacityProperty(), 1, Interpolator.EASE_BOTH)),
                        new KeyFrame(Duration.seconds(delay + 0.6), new KeyValue(dots[i].opacityProperty(), 0.25, Interpolator.EASE_BOTH)));
            }
            timeline.setCycleCount(Animation.INDEFINITE);
            sceneProperty().addListener((o, a, b) -> {
                if (b == null) {
                    timeline.stop();
                }
            });
        }

        void setAnimating(boolean animate) {
            if (animate) {
                timeline.play();
            } else {
                timeline.stop();
            }
        }
    }

    // ------------------------------------------------------------------ properties

    /** The conversation; add a {@link ChatMessage} to show it, or clear the list to reset the view. */
    public final ObservableList<ChatMessage> getMessages() {
        return messages;
    }

    /** Runs when the person sends a message (Enter, or the send button); the handler receives the text they typed.
     * The person's own {@link ChatMessage} is already added to {@link #getMessages()} by the time this runs. */
    public final void setOnSend(Consumer<String> handler) {
        onSend.set(handler);
    }

    public final Consumer<String> getOnSend() {
        return onSend.get();
    }

    public final ObjectProperty<Consumer<String>> onSendProperty() {
        return onSend;
    }

    /** Shows (or hides) a pulsing "the agent is typing" indicator as the last row. */
    public final boolean isAgentTyping() {
        return agentTyping.get();
    }

    public final void setAgentTyping(boolean typing) {
        agentTyping.set(typing);
    }

    public final BooleanProperty agentTypingProperty() {
        return agentTyping;
    }

    /** The text shown instead of the message list while there are no messages yet. */
    public final String getPlaceholderText() {
        return placeholderText.get();
    }

    public final void setPlaceholderText(String text) {
        placeholderText.set(text == null ? "" : text);
    }

    public final StringProperty placeholderTextProperty() {
        return placeholderText;
    }

    /** The prompt shown in the empty input field. */
    public final String getPromptText() {
        return promptText.get();
    }

    public final void setPromptText(String text) {
        promptText.set(text == null ? "" : text);
    }

    public final StringProperty promptTextProperty() {
        return promptText;
    }
}
