package com.devconnect.DevConnect.dto.project;

import com.devconnect.DevConnect.dto.developer.DeveloperSummaryDTO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Response body for a single project (also used as list element).
 * The owner is a bounded DeveloperSummaryDTO, the tech stack is a list of skill names
 * and members are reduced to a count - no entity graph is serialized.
 */
public class ProjectResponseDTO {

    private Long id;
    private String title;
    private String description;
    private String githubUrl;
    private List<String> techStack;
    private DeveloperSummaryDTO owner;
    private int memberCount;
    private LocalDateTime createdAt;

    public ProjectResponseDTO() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getGithubUrl() { return githubUrl; }
    public void setGithubUrl(String githubUrl) { this.githubUrl = githubUrl; }

    public List<String> getTechStack() { return techStack; }
    public void setTechStack(List<String> techStack) { this.techStack = techStack; }

    public DeveloperSummaryDTO getOwner() { return owner; }
    public void setOwner(DeveloperSummaryDTO owner) { this.owner = owner; }

    public int getMemberCount() { return memberCount; }
    public void setMemberCount(int memberCount) { this.memberCount = memberCount; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
