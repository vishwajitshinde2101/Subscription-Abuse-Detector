package com.saas.abusedetector.abuse;

/**
 * Interface for all abuse detection signals
 * Each signal evaluates a specific aspect of user behavior
 */
public interface AbuseSignal {

    /**
     * Evaluates this signal against the given abuse context
     * @param context The abuse context containing user data
     * @return Signal result with score and details
     */
    SignalResult evaluate(AbuseContext context);

    /**
     * Returns the name of this signal
     */
    String getSignalName();
}
