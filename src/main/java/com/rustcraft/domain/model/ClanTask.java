package com.rustcraft.domain.model;

import java.util.*;

/**
 * Clan task / bounty board entry with optional treasury reward and optional leader review.
 */
public class ClanTask {
    public enum Status {
        OPEN,
        IN_PROGRESS,
        PENDING_REVIEW,
        COMPLETED
    }

    private final UUID id;
    private final UUID clanId;
    private final String title;
    private final String description;
    private final UUID creatorUuid;
    private final String creatorName;
    private final Set<UUID> assigneeUuids = new LinkedHashSet<>();
    private final Set<String> assigneeNames = new LinkedHashSet<>();
    private final double reward;
    private final boolean requireReview;
    private Status status;
    private final long createdAt;

    public ClanTask(UUID id, UUID clanId, String title, String description,
                    UUID creatorUuid, String creatorName, double reward,
                    boolean requireReview, Status status, long createdAt) {
        this.id = Objects.requireNonNull(id);
        this.clanId = Objects.requireNonNull(clanId);
        this.title = Objects.requireNonNull(title);
        this.description = description != null ? description : "";
        this.creatorUuid = Objects.requireNonNull(creatorUuid);
        this.creatorName = creatorName != null ? creatorName : "Unknown";
        this.reward = Math.max(0.0, reward);
        this.requireReview = requireReview;
        this.status = status != null ? status : Status.OPEN;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getClanId() { return clanId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public UUID getCreatorUuid() { return creatorUuid; }
    public String getCreatorName() { return creatorName; }
    public double getReward() { return reward; }
    public boolean isRequireReview() { return requireReview; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public long getCreatedAt() { return createdAt; }

    public Set<UUID> getAssigneeUuids() { return Collections.unmodifiableSet(assigneeUuids); }
    public Set<String> getAssigneeNames() { return Collections.unmodifiableSet(assigneeNames); }

    public boolean isAssigned(UUID playerUuid) {
        return playerUuid != null && assigneeUuids.contains(playerUuid);
    }

    public void addAssignee(UUID uuid, String name) {
        if (uuid != null) {
            assigneeUuids.add(uuid);
            assigneeNames.add(name != null ? name : uuid.toString().substring(0, 8));
            if (status == Status.OPEN) {
                status = Status.IN_PROGRESS;
            }
        }
    }

    public String serializeAssignees() {
        List<String> pairs = new ArrayList<>();
        Iterator<UUID> uIt = assigneeUuids.iterator();
        Iterator<String> nIt = assigneeNames.iterator();
        while (uIt.hasNext() && nIt.hasNext()) {
            pairs.add(uIt.next() + "|" + nIt.next().replace(",", "").replace("|", ""));
        }
        return String.join(",", pairs);
    }

    public void loadSerializedAssignees(String serialized) {
        assigneeUuids.clear();
        assigneeNames.clear();
        if (serialized == null || serialized.isBlank()) return;
        for (String pair : serialized.split(",")) {
            String[] parts = pair.split("\\|", 2);
            if (parts.length == 2) {
                try {
                    assigneeUuids.add(UUID.fromString(parts[0].trim()));
                    assigneeNames.add(parts[1].trim());
                } catch (IllegalArgumentException ignored) {}
            }
        }
    }
}
