package com.courseassist.ingestion.parse;

import java.time.Duration;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Converts subtitle time codes to {@link Duration} and back to a readable label.
 *
 * <p>Two notations are accepted:
 * <ul>
 *   <li>WebVTT: {@code 00:02.730} (minutes:seconds.millis, hours optional)</li>
 *   <li>SRT: {@code 00:00:02,730} (hours:minutes:seconds,millis)</li>
 * </ul>
 */
public final class TimeCodes {

    private static final Pattern TIME_CODE =
            Pattern.compile("(?:(\\d{1,2}):)?(\\d{1,2}):(\\d{2})[.,](\\d{1,3})");

    private TimeCodes() {
    }

    /** Parses one time code such as {@code "00:02.730"} or {@code "00:00:02,730"}. */
    public static Duration parse(String value) {
        Matcher matcher = TIME_CODE.matcher(value.trim());
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Not a subtitle time code: " + value);
        }
        long hours = matcher.group(1) == null ? 0 : Long.parseLong(matcher.group(1));
        long minutes = Long.parseLong(matcher.group(2));
        long seconds = Long.parseLong(matcher.group(3));
        // "730" is 730 ms, "7" is 700 ms: pad to three digits before reading the number
        long millis = Long.parseLong((matcher.group(4) + "00").substring(0, 3));
        return Duration.ofHours(hours)
                .plusMinutes(minutes)
                .plusSeconds(seconds)
                .plusMillis(millis);
    }

    /**
     * Formats a time for people reading an answer: {@code "02:15"}, or {@code "1:02:15"} from one hour on.
     */
    public static String format(Duration duration) {
        long totalSeconds = duration.toSeconds();
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        if (hours > 0) {
            return String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.ROOT, "%02d:%02d", minutes, seconds);
    }
}
