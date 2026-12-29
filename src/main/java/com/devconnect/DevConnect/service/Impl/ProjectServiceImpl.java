package com.devconnect.DevConnect.service.Impl;

import com.devconnect.DevConnect.dto.project.CreateProjectRequestDTO;
import com.devconnect.DevConnect.dto.project.PatchProjectRequestDTO;
import com.devconnect.DevConnect.dto.project.ProjectResponseDTO;
import com.devconnect.DevConnect.dto.project.UpdateProjectRequestDTO;
import com.devconnect.DevConnect.exception.DuplicateResourceException;
import com.devconnect.DevConnect.exception.ResourceNotFoundException;
import com.devconnect.DevConnect.mapper.ProjectMapper;
import com.devconnect.DevConnect.model.Developer;
import com.devconnect.DevConnect.model.Project;
import com.devconnect.DevConnect.model.ProjectMember;
import com.devconnect.DevConnect.model.ProjectMemberRole;
import com.devconnect.DevConnect.repository.DeveloperRepository;
import com.devconnect.DevConnect.repository.ProjectRepository;
import com.devconnect.DevConnect.service.ProjectService;
import com.devconnect.DevConnect.service.SkillResolver;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class ProjectServiceImpl implements ProjectService {

    private final ProjectRepository projectRepository;
    private final DeveloperRepository developerRepository;
    private final ProjectMapper projectMapper;
    private final SkillResolver skillResolver;

    public ProjectServiceImpl(ProjectRepository projectRepository,
                              DeveloperRepository developerRepository,
                              ProjectMapper projectMapper,
                              SkillResolver skillResolver) {
        this.projectRepository = projectRepository;
        this.developerRepository = developerRepository;
        this.projectMapper = projectMapper;
        this.skillResolver = skillResolver;
    }

    @Override
    public List<ProjectResponseDTO> getAllProjects() {
        return projectRepository.findAll(Sort.by("projectId"))
                .stream()
                .map(projectMapper::toResponse)
                .toList();
    }

    @Override
    public ProjectResponseDTO getProjectById(Long id) {
        return projectMapper.toResponse(findProjectOrThrow(id));
    }

    @Override
    public List<ProjectResponseDTO> getProjectsBySkill(String skill) {
        if (skill == null || skill.isBlank()) {
            throw new IllegalArgumentException("Skill cannot be null or empty");
        }

        return projectRepository.findDistinctByTechStackSkillName(skill.trim())
                .stream()
                .map(projectMapper::toResponse)
                .toList();
    }

    @Override
    public List<ProjectResponseDTO> getProjectsByDeveloperId(Long developerId) {
        // Unknown developer -> 404; known developer without projects -> empty list.
        if (!developerRepository.existsById(developerId)) {
            throw new ResourceNotFoundException("Developer", "id", developerId);
        }

        return projectRepository.findAllByDeveloperId(developerId)
                .stream()
                .map(projectMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public ProjectResponseDTO createProject(CreateProjectRequestDTO request) {
        if (request.getOwnerId() == null) {
            throw new IllegalArgumentException("ownerId is required");
        }

        // Resolve the related entity ID through its repository before assigning it.
        Developer owner = developerRepository.findById(request.getOwnerId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Developer", "id", request.getOwnerId()));

        String title = request.getTitle().trim();
        if (projectRepository.existsByOwnerDeveloperIdAndProjectTitleIgnoreCase(owner.getDeveloperId(), title)) {
            throw new DuplicateResourceException("Project", "title", title);
        }

        Project project = projectMapper.toEntity(request);
        project.setOwner(owner);
        project.setTechStack(skillResolver.resolve(request.getTechStack()));
        // The owner is also recorded as a member (cascade = ALL on Project.members).
        project.addMember(new ProjectMember(owner, project, ProjectMemberRole.OWNER));

        Project saved = projectRepository.save(project);
        return projectMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public ProjectResponseDTO replaceProject(Long id, UpdateProjectRequestDTO request) {
        Project project = findProjectOrThrow(id);
        checkTitleNotDuplicated(project, request.getTitle().trim());

        projectMapper.applyFullUpdate(project, request);
        project.setTechStack(skillResolver.resolve(request.getTechStack()));

        return projectMapper.toResponse(projectRepository.saveAndFlush(project));
    }

    @Override
    @Transactional
    public ProjectResponseDTO updateProject(Long id, PatchProjectRequestDTO request) {
        Project project = findProjectOrThrow(id);
        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            checkTitleNotDuplicated(project, request.getTitle().trim());
        }

        projectMapper.applyPatch(project, request);
        if (request.getTechStack() != null) {
            project.setTechStack(skillResolver.resolve(request.getTechStack()));
        }

        return projectMapper.toResponse(projectRepository.saveAndFlush(project));
    }

    // --- helpers --------------------------------------------------------------

    private Project findProjectOrThrow(Long id) {
        return projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project", "id", id));
    }

    private void checkTitleNotDuplicated(Project project, String title) {
        Long ownerId = project.getOwner().getDeveloperId();
        if (projectRepository.existsByOwnerDeveloperIdAndProjectTitleIgnoreCaseAndProjectIdNot(
                ownerId, title, project.getProjectId())) {
            throw new DuplicateResourceException("Project", "title", title);
        }
    }
}
