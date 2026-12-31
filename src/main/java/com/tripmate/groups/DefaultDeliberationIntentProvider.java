package com.tripmate.groups;

import org.springframework.stereotype.Component;

@Component
public class DefaultDeliberationIntentProvider implements DeliberationIntentProvider {
    @Override
    public IntentSuggestion suggest(IntentContext context) {
        String topic = context.recentMessages().stream().findFirst().orElse("本次出行安排");
        String text = context.recentMessages().stream().reduce("", (a, b) -> a + b);
        String type = text.matches(".*(吃|餐|菜|美食|饭).*心?" ) ? "DINING"
                : text.matches(".*(玩|活动|景点|娱乐).*" ) ? "ACTIVITY"
                : text.matches(".*(地点|去哪|住|酒店|位置).*" ) ? "PLACE" : "GENERAL";
        return new IntentSuggestion("确认协商议题", "根据群聊上下文整理出的共同议题", java.util.List.of(topic), type);
    }
}
