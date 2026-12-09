package com.fyporbit.app.core.insight;

/**
 * Where a suggestion came from. Every insight card shows this label, so nobody mistakes a
 * keyword rule for an AI answer. AI_PROVIDER is only used for a real response from the hosted
 * service (see AiGateway); this build has none configured.
 */
public enum InsightSource {
    ON_DEVICE("⚙ On-device · not AI"),
    TEMPLATE("💡 Starter idea · not AI"),
    AI_PROVIDER("AI provider response");

    public final String label;

    InsightSource(String label) {
        this.label = label;
    }
}
