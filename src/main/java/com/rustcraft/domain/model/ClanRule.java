package com.rustcraft.domain.model;

import java.util.Objects;
import java.util.UUID;

public class ClanRule {
    private final UUID id;
    private final UUID clanId;
    private int order;
    private String text;

    public ClanRule(UUID id, UUID clanId, int order, String text) {
        this.id = Objects.requireNonNull(id);
        this.clanId = Objects.requireNonNull(clanId);
        this.order = Math.max(1, order);
        this.text = Objects.requireNonNull(text);
    }

    public UUID getId() { return id; }
    public UUID getClanId() { return clanId; }
    public int getOrder() { return order; }
    public void setOrder(int order) { this.order = Math.max(1, order); }
    public String getText() { return text; }
    public void setText(String text) { this.text = Objects.requireNonNull(text); }
}
