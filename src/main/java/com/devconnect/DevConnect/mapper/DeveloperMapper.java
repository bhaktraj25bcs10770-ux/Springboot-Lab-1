package com.devconnect.DevConnect.mapper;

import com.devconnect.DevConnect.dto.developer.*;
import com.devconnect.DevConnect.model.Developer;
import com.devconnect.DevConnect.model.Skill;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Converts between developer DTOs and the Developer entity.
 * Only copies client-editable fields - id, createdAt and updatedAt are never touched.
 * Relationships (skills) are resolved by the service through repositories and
 * assigned separately.
 */
@Component
public class DeveloperMapper {

    public Developer toEntity(CreateDeveloperRequestDTO dto) {
        Developer developer = new Developer();
        developer.setName(MappingUtils.trim(dto.getName()));
        developer.setEmail(MappingUtils.normalizeEmail(dto.getEmail()));
        developer.setPhoneNumber(MappingUtils.trim(dto.getPhoneNumber()));
        developer.setBio(MappingUtils.trim(dto.getBio()));
        developer.setGitHubURL(MappingUtils.blankToNull(dto.getGithubUrl()));
        developer.setLinkedInURL(MappingUtils.blankToNull(dto.getLinkedInUrl()));
        developer.setYearsOfExperience(dto.getYearsOfExperience());
        return developer;
    }

    /** PUT: every editable field is overwritten (optional fields may become null). */
    public void applyFullUpdate(Developer developer, UpdateDeveloperRequestDTO dto) {
        developer.setName(MappingUtils.trim(dto.getName()));
        developer.setEmail(MappingUtils.normalizeEmail(dto.getEmail()));
        developer.setPhoneNumber(MappingUtils.trim(dto.getPhoneNumber()));
        developer.setBio(MappingUtils.trim(dto.getBio()));
        developer.setGitHubURL(MappingUtils.blankToNull(dto.getGithubUrl()));
        developer.setLinkedInURL(MappingUtils.blankToNull(dto.getLinkedInUrl()));
        developer.setYearsOfExperience(dto.getYearsOfExperience());
    }

    /** PATCH: null = unchanged; "" clears optional URL fields; blank required fields are rejected. */
    public void applyPatch(Developer developer, PatchDeveloperRequestDTO dto) {
        if (dto.getName() != null) {
            developer.setName(MappingUtils.requireNotBlank(dto.getName(), "name"));
        }
        if (dto.getEmail() != null) {
            developer.setEmail(MappingUtils.normalizeEmail(
                    MappingUtils.requireNotBlank(dto.getEmail(), "email")));
        }
        if (dto.getPhoneNumber() != null) {
            developer.setPhoneNumber(MappingUtils.requireNotBlank(dto.getPhoneNumber(), "phoneNumber"));
        }
        if (dto.getBio() != null) {
            developer.setBio(MappingUtils.requireNotBlank(dto.getBio(), "bio"));
        }
        if (dto.getGithubUrl() != null) {
            developer.setGitHubURL(MappingUtils.blankToNull(dto.getGithubUrl()));
        }
        if (dto.getLinkedInUrl() != null) {
            developer.setLinkedInURL(MappingUtils.blankToNull(dto.getLinkedInUrl()));
        }
        if (dto.getYearsOfExperience() != null) {
            developer.setYearsOfExperience(dto.getYearsOfExperience());
        }
    }

    public DeveloperResponseDTO toResponse(Developer developer) {
        DeveloperResponseDTO response = new DeveloperResponseDTO();
        response.setId(developer.getDeveloperId());
        response.setName(developer.getName());
        response.setEmail(developer.getEmail());
        response.setPhoneNumber(developer.getPhoneNumber());
        response.setBio(developer.getBio());
        response.setYearsOfExperience(developer.getYearsOfExperience());
        response.setGithubUrl(developer.getGitHubURL());
        response.setLinkedInUrl(developer.getLinkedInURL());
        response.setSkills(skillNames(developer.getSkills()));
        response.setActiveProjectCount(developer.getActiveProjectCount());
        response.setCreatedAt(developer.getCreatedAt());
        response.setUpdatedAt(developer.getUpdatedAt());
        return response;
    }

    public DeveloperSummaryDTO toSummary(Developer developer) {
        if (developer == null) {
            return null;
        }
        return new DeveloperSummaryDTO(
                developer.getDeveloperId(), developer.getName(), developer.getEmail());
    }

    static List<String> skillNames(List<Skill> skills) {
        if (skills == null) {
            return List.of();
        }
        return skills.stream()
                .map(Skill::getName)
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }
}
