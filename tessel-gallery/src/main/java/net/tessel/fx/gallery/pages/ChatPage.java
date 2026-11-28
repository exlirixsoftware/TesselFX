package net.tessel.fx.gallery.pages;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.util.Duration;
import net.tessel.fx.components.ChatMessage;
import net.tessel.fx.components.ChatView;
import net.tessel.fx.gallery.Page;

public class ChatPage extends Page {

    public ChatPage() {
        super("Chat", "A conversation view with a send bar, for talking to an AI agent you embed in your app.");

        ChatView chat = new ChatView();
        chat.setPrefHeight(520);
        chat.getMessages().addAll(
                new ChatMessage(ChatMessage.Role.SYSTEM, "Today"),
                new ChatMessage(ChatMessage.Role.AGENT, "Hi! I'm a stand-in agent for this demo - type something and I will echo it back, a word at a time."),
                new ChatMessage(ChatMessage.Role.USER, "Can it really stream replies in?"),
                new ChatMessage(ChatMessage.Role.AGENT, "Yes - ChatMessage.appendText(...) grows a reply as tokens arrive, and the bubble updates live."));
        chat.setOnSend(text -> fakeReply(chat, text));

        add(section("ChatView", chat,
                caption("getMessages() holds the conversation; setOnSend(...) receives what the person typed (their message is "
                        + "already added). ChatMessage.Role.USER / AGENT / SYSTEM control the bubble style, and setAgentTyping(true) "
                        + "shows the pulsing \"typing\" indicator while a reply is on its way.")));
    }

    /** Stands in for a real agent call: "types" a short reply back, one word at a time. */
    private static void fakeReply(ChatView chat, String sent) {
        chat.setAgentTyping(true);
        String[] words = ("You said: \"" + sent + "\". A real agent would reply here instead.").split(" ");
        ChatMessage reply = new ChatMessage(ChatMessage.Role.AGENT, "");
        Timeline typing = new Timeline();
        for (int i = 0; i < words.length; i++) {
            int index = i;
            typing.getKeyFrames().add(new KeyFrame(Duration.millis(90).multiply(i + 1), e -> {
                if (index == 0) {
                    chat.setAgentTyping(false);
                    chat.getMessages().add(reply);
                }
                reply.appendText((index == 0 ? "" : " ") + words[index]);
            }));
        }
        typing.play();
    }
}
