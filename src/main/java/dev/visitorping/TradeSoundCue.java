package dev.visitorping;

import java.util.concurrent.TimeUnit;

final class TradeSoundCue {
    private static final long SETTLE_TIME = TimeUnit.MILLISECONDS.toNanos(350);
    private static final long NOTE_INTERVAL = TimeUnit.MILLISECONDS.toNanos(140);

    enum Note {
        DING, BASS_FIRST, BASS_SECOND, BASS_THIRD
    }

    private static final Note[] DING = {Note.DING};
    private static final Note[] WARNING = {Note.BASS_FIRST, Note.BASS_SECOND, Note.BASS_THIRD};
    private TradeComparison.Status observed;
    private TradeComparison.Status announced;
    private Note[] queued = DING;
    private int next;
    private long dueAt;

    void observe(TradeComparison.Status status, long now) {
        if (status == observed) {
            return;
        }
        observed = status;
        if (status == TradeComparison.Status.CHECKED) announced = null;
        next = queued.length;
        if (status != announced && (status == TradeComparison.Status.MATCH || status == TradeComparison.Status.CHANGED)) {
            queued = status == TradeComparison.Status.MATCH ? DING : WARNING;
            next = 0;
            dueAt = now + SETTLE_TIME;
        }
    }

    Note poll(long now) {
        if (next >= queued.length || now - dueAt < 0) {
            return null;
        }
        if (next == 0) {
            announced = observed;
        }
        dueAt = now + NOTE_INTERVAL;
        return queued[next++];
    }

    void reset() {
        observed = null;
        announced = null;
        next = queued.length;
    }
}
