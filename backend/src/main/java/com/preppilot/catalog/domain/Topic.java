package com.preppilot.catalog.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.Set;
import java.util.TreeSet;

@Entity
@Table(name = "topics")
public class Topic {
    @Id
    private String id;

    @Column(name = "parent_id")
    private String parentId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String description;

    @Column(name = "learn_minutes", nullable = false)
    private int learnMinutes;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private boolean active;

    @ElementCollection(fetch = FetchType.EAGER) // Every reader needs them; default_batch_fetch_size avoids N+1.
    @CollectionTable(name = "topic_prerequisites", joinColumns = @JoinColumn(name = "topic_id"))
    @Column(name = "prerequisite_topic_id")
    private Set<String> prerequisites = new TreeSet<>();

    @Version
    @Column(name = "lock_version", nullable = false)
    private Long lockVersion;

    protected Topic() {}

    public Topic(String id) {
        this.id = id;
    }

    public void describe(String parentId, String name, String description, int learnMinutes, int position,
            boolean active) {
        this.parentId = parentId;
        this.name = name.strip();
        this.description = description.strip();
        this.learnMinutes = learnMinutes;
        this.position = position;
        this.active = active;
    }

    public void replacePrerequisites(Set<String> topicIds) {
        prerequisites.retainAll(topicIds);
        prerequisites.addAll(topicIds);
    }

    public String getId() {
        return id;
    }

    public String getParentId() {
        return parentId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public int getLearnMinutes() {
        return learnMinutes;
    }

    public int getPosition() {
        return position;
    }

    public boolean isActive() {
        return active;
    }

    public Set<String> getPrerequisites() {
        return Set.copyOf(prerequisites);
    }
}
