package com.deepakcaterers.api.inquiry;

import com.deepakcaterers.api.common.ApiException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Keeps spam out of the public form: a few inquiries per address and hour, and a ceiling per day for everybody
 * together. Phones on one mobile network can share an address, so the limit per address is not too tight.
 * In memory: one server, and starting from zero after a restart does no harm.
 */
@Component
@RequiredArgsConstructor
public class InquiryLimiter {

    static final int PER_ADDRESS_AND_HOUR = 10;
    static final int PER_DAY = 200;

    private final Clock clock;
    private final Map<String, Deque<Instant>> byAddress = new HashMap<>();
    private final Deque<Instant> all = new ArrayDeque<>();

    /** Counts one inquiry, or throws 429 when there were too many. */
    public synchronized void check(String address) {
        Instant now = clock.instant();
        dropOlderThan(all, now.minus(Duration.ofDays(1)));
        Instant hourAgo = now.minus(Duration.ofHours(1));
        byAddress.values().removeIf(times -> {
            dropOlderThan(times, hourAgo);
            return times.isEmpty();
        });

        Deque<Instant> mine = byAddress.getOrDefault(address, new ArrayDeque<>());
        if (all.size() >= PER_DAY || mine.size() >= PER_ADDRESS_AND_HOUR) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_INQUIRIES",
                    "Too many inquiries – please call instead");
        }
        mine.addLast(now);
        byAddress.put(address, mine);
        all.addLast(now);
    }

    private static void dropOlderThan(Deque<Instant> times, Instant limit) {
        while (!times.isEmpty() && times.peekFirst().isBefore(limit)) {
            times.removeFirst();
        }
    }
}
