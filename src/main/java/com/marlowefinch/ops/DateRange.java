package com.marlowefinch.ops;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * A closed date range for the query endpoints.
 *
 * Both bounds default to "the last 30 days ending today"; a missing or blank parameter
 * means the default. {@link #resolve(String, String, Clock)} validates the request
 * parameters (TODO-232): each given bound must be an ISO date, and once both are known
 * {@code from} must be on or before {@code to} and the range may span at most
 * {@value #MAX_SPAN_DAYS} days. Violations are reported together as an
 * {@link InvalidQueryParametersException}. The constructor itself does not validate, so
 * code that builds a range directly (repository tests) may still use a backwards range.
 */
public record DateRange(LocalDate from, LocalDate to) {

    public static final int DEFAULT_DAYS = 30;
    public static final int MAX_SPAN_DAYS = 366;

    static final String FROM_FORMAT = "from must be an ISO date (YYYY-MM-DD)";
    static final String TO_FORMAT = "to must be an ISO date (YYYY-MM-DD)";
    static final String ORDER = "from must be on or before to";
    static final String SPAN = "range must span at most " + MAX_SPAN_DAYS + " days";

    /** Resolves and validates the range, throwing if any parameter is invalid. */
    public static DateRange resolve(String from, String to, Clock clock) {
        List<String> errors = new ArrayList<>();
        DateRange range = resolve(from, to, clock, errors);
        if (!errors.isEmpty()) {
            throw new InvalidQueryParametersException(errors);
        }
        return range;
    }

    /**
     * Resolves the range, appending any validation messages to {@code errors} instead of
     * throwing, so a caller can report them together with its own parameter errors.
     * Returns {@code null} when a message was added.
     */
    static DateRange resolve(String from, String to, Clock clock, List<String> errors) {
        LocalDate today = LocalDate.now(clock);
        int before = errors.size();
        LocalDate start = isBlank(from) ? today.minusDays(DEFAULT_DAYS) : parse(from, FROM_FORMAT, errors);
        LocalDate end = isBlank(to) ? today : parse(to, TO_FORMAT, errors);
        if (start == null || end == null) {
            return null;
        }
        if (start.isAfter(end)) {
            errors.add(ORDER);
        } else if (ChronoUnit.DAYS.between(start, end) > MAX_SPAN_DAYS) {
            errors.add(SPAN);
        }
        return errors.size() == before ? new DateRange(start, end) : null;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static LocalDate parse(String value, String message, List<String> errors) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            errors.add(message);
            return null;
        }
    }
}
