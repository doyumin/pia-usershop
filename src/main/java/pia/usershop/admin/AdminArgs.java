package pia.usershop.admin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/** 관리자 명령어 인자 처리 (Bukkit 에 의존하지 않는다). */
public final class AdminArgs {

    private static final int MAX_DIGITS = 15;

    private AdminArgs() {
    }

    /** 금액. 쉼표는 무시한다. 숫자가 아니거나 너무 크거나 (allowZero 가 아닐 때) 0 이하면 null. */
    public static Long parseAmount(String text, boolean allowZero) {
        if (text == null) {
            return null;
        }
        String digits = text.replace(",", "").strip();
        if (digits.isEmpty() || digits.length() > MAX_DIGITS || !digits.chars().allMatch(c -> c >= '0' && c <= '9')) {
            return null;
        }
        long value = Long.parseLong(digits);
        return value > 0 || (allowZero && value == 0) ? value : null;
    }

    /** 좌표 같은 정수 (음수 허용). 아니면 null. */
    public static Integer parseInt(String text) {
        try {
            return text == null ? null : Integer.valueOf(text.strip());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /** 사용자가 입력한 쪽 번호(1부터)를 0부터 시작하는 쪽 번호로. 없거나 잘못되면 0. */
    public static int pageIndex(String[] args, int position) {
        if (args.length <= position) {
            return 0;
        }
        Long value = parseAmount(args[position], false);
        return value == null || value > 100_000 ? 0 : (int) (value - 1);
    }

    /** args[from..] 을 공백으로 이은 글자. 없으면 빈 글자. */
    public static String joinFrom(String[] args, int from) {
        return from >= args.length ? "" : String.join(" ", List.of(args).subList(from, args.length));
    }

    /** 앞부분이 prefix 와 같은(대소문자 무시) 후보만 남긴다. */
    public static List<String> filterPrefix(Collection<String> candidates, String prefix) {
        String lower = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<>();
        for (String candidate : candidates) {
            if (candidate.toLowerCase(Locale.ROOT).startsWith(lower)) {
                result.add(candidate);
            }
        }
        return result;
    }
}
