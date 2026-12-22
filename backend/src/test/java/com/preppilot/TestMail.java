package com.preppilot;

import com.preppilot.identity.application.ResetMailer;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.springframework.context.annotation.Primary;

@Primary
public class TestMail implements ResetMailer {
    public record Sent(String email, String token) {}

    private final BlockingQueue<Sent> sent = new LinkedBlockingQueue<>();

    @Override
    public boolean isOn() {
        return true;
    }

    @Override
    public void send(String email, String token) {
        sent.add(new Sent(email, token));
    }

    /** The next message, or null if none arrives in time. */
    public Sent next(long waitMillis) throws InterruptedException {
        return sent.poll(waitMillis, TimeUnit.MILLISECONDS);
    }
}
