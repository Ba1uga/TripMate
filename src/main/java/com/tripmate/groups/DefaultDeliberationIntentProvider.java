package com.tripmate.groups;

import org.springframework.stereotype.Component;

@Component
public class DefaultDeliberationIntentProvider implements DeliberationIntentProvider {
    @Override
    public IntentSuggestion suggest(IntentContext context) {
        String topic = context.recentMessages().stream().findFirst().orElse("本次出行安排");
        return new IntentSuggestion("确认协商议题", "根据群聊上下文整理出的共同议题", java.util.List.of(topic));
    }
}
