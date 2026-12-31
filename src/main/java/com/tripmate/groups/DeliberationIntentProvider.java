package com.tripmate.groups;

import java.util.List;

public interface DeliberationIntentProvider {
    IntentSuggestion suggest(IntentContext context);

    record IntentContext(Long groupId, Long requesterId, List<String> recentMessages) {}
    record IntentSuggestion(String title, String summary, List<String> options) {}
}
