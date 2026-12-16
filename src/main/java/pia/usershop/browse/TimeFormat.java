package pia.usershop.browse;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** 날짜 표시 (yyyy-MM-dd HH:mm). */
public final class TimeFormat {

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private TimeFormat() {
    }

    public static String format(long epochMillis, ZoneId zone) {
        return FORMAT.format(Instant.ofEpochMilli(epochMillis).atZone(zone));
    }

    /** 서버 시간대로 표시. */
    public static String format(long epochMillis) {
        return format(epochMillis, ZoneId.systemDefault());
    }
}
