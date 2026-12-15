package kz.olzhas.workload.config;

import jakarta.validation.MessageInterpolator;

import java.util.Locale;

/**
 * Validation messages end up in the logs, so they are always in English whatever
 * the locale of the host.
 */
public class EnglishMessageInterpolator implements MessageInterpolator {
    private final MessageInterpolator delegate;

    public EnglishMessageInterpolator(MessageInterpolator delegate) {
        this.delegate = delegate;
    }

    @Override
    public String interpolate(String template, Context context) {
        return delegate.interpolate(template, context, Locale.ENGLISH);
    }

    @Override
    public String interpolate(String template, Context context, Locale locale) {
        return delegate.interpolate(template, context, Locale.ENGLISH);
    }
}
