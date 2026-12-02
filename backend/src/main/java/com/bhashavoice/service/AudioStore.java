package com.bhashavoice.service;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Short-lived in-memory audio, fetched by an unguessable id. Nothing is written to disk and user text is
 * not kept. ponytail: in-memory, lost on restart; move to object storage if audio must outlive the process.
 */
@Component
public class AudioStore {
    static final Duration TTL = Duration.ofMinutes(30);
    static final int MAX_ITEMS = 30;

    private record Item(byte[] bytes, Instant expires) { }

    private final LinkedHashMap<String, Item> items = new LinkedHashMap<>();

    public synchronized String put(byte[] audio) {
        evict();
        if (items.size() >= MAX_ITEMS) items.remove(items.keySet().iterator().next());
        String id = UUID.randomUUID().toString();
        items.put(id, new Item(audio, Instant.now().plus(TTL)));
        return id;
    }

    public synchronized Optional<byte[]> get(String id) {
        evict();
        return Optional.ofNullable(items.get(id)).map(Item::bytes);
    }

    private void evict() {
        Instant now = Instant.now();
        for (Iterator<Map.Entry<String, Item>> it = items.entrySet().iterator(); it.hasNext(); ) {
            if (it.next().getValue().expires().isBefore(now)) it.remove();
        }
    }
}
