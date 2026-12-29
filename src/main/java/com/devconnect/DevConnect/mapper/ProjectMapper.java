package com.devconnect.DevConnect.mapper;

import com.devconnect.DevConnect.dto.project.*;
import com.devconnect.DevConnect.model.Project;
import org.springframework.stereotype.Component;

/**
 * Converts between project DTOs and the Project entity.
 * projectId, createdAt, owner and members are never set from client input here;
 * the service resolves the owner and tech stack through repositories.
 */
@Component
public class ProjectMapper {

    private final DeveloperMapper developerMapper;

    public ProjectMapper(DeveloperMapper developerMapper) {
        this.developerMapper = developerMapper;
    }

    public Project toEntity(CreateProjectRequestDTO dto) {
        Project project = new Project();
        project.setProjectTitle(MappingUtils.trim(dto.getTitle()));
        project.setDescription(MappingUtils.trim(dto.getDescription()));
        project.setGithubUrl(MappingUtils.blankToNull(dto.getGithubUrl()));
        return project;
    }

    /** PUT: overwrite every editable field. */
    public void applyFullUpdate(Project project, UpdateProjectRequestDTO dto) {
        project.setProjectTitle(MappingUtils.trim(dto.getTitle()));
        project.setDescription(MappingUtils.trim(dto.getDescription()));
        project.setGithubUrl(MappingUtils.blankToNull(dto.getGithubUrl()));
    }

    /** PATCH: null = unchanged; "" clears githubUrl; blank title/description rejected. */
    public void applyPatch(Project project, PatchProjectRequestDTO dto) {
        if (dto.getTitle() != null) {
            project.setProjectTitle(MappingUtils.requireNotBlank(dto.getTitle(), "title"));
        }
        if (dto.getDescription() != null) {
            project.setDescription(MappingUtils.requireNotBlank(dto.getDescription(), "description"));
        }
        if (dto.getGithubUrl() != null) {
            project.setGithubUrl(MappingUtils.blankToNull(dto.getGithubUrl()));
        }
    }

    public ProjectResponseDTO toResponse(Project project) {
        ProjectResponseDTO response = new ProjectResponseDTO();
        response.setId(project.getProjectId());
        response.setTitle(project.getProjectTitle());
        response.setDescription(project.getDescription());
        response.setGithubUrl(project.getGithubUrl());
        response.setTechStack(DeveloperMapper.skillNames(project.getTechStack()));
        response.setOwner(developerMapper.toSummary(project.getOwner()));
        response.setMemberCount(project.getMembers() == null ? 0 : project.getMembers().size());
        response.setCreatedAt(project.getCreatedAt());
        return response;
    }
}
