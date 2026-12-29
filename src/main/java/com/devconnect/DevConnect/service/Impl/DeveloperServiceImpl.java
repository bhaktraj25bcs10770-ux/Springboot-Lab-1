package com.devconnect.DevConnect.service.Impl;

import com.devconnect.DevConnect.dto.PageResponseDTO;
import com.devconnect.DevConnect.dto.developer.CreateDeveloperRequestDTO;
import com.devconnect.DevConnect.dto.developer.DeveloperResponseDTO;
import com.devconnect.DevConnect.dto.developer.PatchDeveloperRequestDTO;
import com.devconnect.DevConnect.dto.developer.UpdateDeveloperRequestDTO;
import com.devconnect.DevConnect.exception.DuplicateResourceException;
import com.devconnect.DevConnect.exception.ResourceNotFoundException;
import com.devconnect.DevConnect.mapper.DeveloperMapper;
import com.devconnect.DevConnect.model.Developer;
import com.devconnect.DevConnect.repository.DeveloperRepository;
import com.devconnect.DevConnect.service.DeveloperService;
import com.devconnect.DevConnect.service.SkillResolver;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class DeveloperServiceImpl implements DeveloperService {

    /** Entity properties the list endpoint may be sorted by. */
    private static final Set<String> SORTABLE_FIELDS =
            Set.of("developerId", "name", "email", "yearsOfExperience", "createdAt", "updatedAt");

    private static final int MAX_PAGE_SIZE = 100;

    private final DeveloperRepository developerRepository;
    private final DeveloperMapper developerMapper;
    private final SkillResolver skillResolver;

    public DeveloperServiceImpl(DeveloperRepository developerRepository,
                                DeveloperMapper developerMapper,
                                SkillResolver skillResolver) {
        this.developerRepository = developerRepository;
        this.developerMapper = developerMapper;
        this.skillResolver = skillResolver;
    }

    @Override
    public PageResponseDTO<DeveloperResponseDTO> getAllDevelopers(
            int page,
            int size,
            String sortBy,
            String order
    ) {
        if (page < 0) {
            throw new IllegalArgumentException("page must be 0 or greater");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        if (!SORTABLE_FIELDS.contains(sortBy)) {
            throw new IllegalArgumentException("sortBy must be one of " + SORTABLE_FIELDS);
        }

        Sort sort = "desc".equalsIgnoreCase(order)
                ? Sort.by(sortBy).descending()
                : Sort.by(sortBy).ascending();

        Pageable pageable = PageRequest.of(page, size, sort);
        Page<Developer> developerPage = developerRepository.findAll(pageable);

        // Map entities -> DTOs while the transaction (and lazy collections) are still open.
        return PageResponseDTO.from(developerPage.map(developerMapper::toResponse));
    }

    @Override
    public DeveloperResponseDTO getDeveloperById(Long developerId) {
        return developerMapper.toResponse(findDeveloperOrThrow(developerId));
    }

    @Override
    public List<DeveloperResponseDTO> getDevelopersBySkill(String skill) {
        if (skill == null || skill.isBlank()) {
            throw new IllegalArgumentException("Skill cannot be null or empty");
        }

        return developerRepository.findDistinctBySkillName(skill.trim())
                .stream()
                .map(developerMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public DeveloperResponseDTO createDeveloper(CreateDeveloperRequestDTO request) {
        String email = normalizeEmail(request.getEmail());
        String phoneNumber = request.getPhoneNumber().trim();

        if (developerRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("Developer", "email", email);
        }
        if (developerRepository.existsByPhoneNumber(phoneNumber)) {
            throw new DuplicateResourceException("Developer", "phoneNumber", phoneNumber);
        }

        Developer newDeveloper = developerMapper.toEntity(request);
        newDeveloper.replaceSkills(skillResolver.resolve(request.getSkills()));

        Developer savedDeveloper = developerRepository.save(newDeveloper);
        return developerMapper.toResponse(savedDeveloper);
    }

    @Override
    @Transactional
    public DeveloperResponseDTO replaceDeveloper(Long developerId, UpdateDeveloperRequestDTO request) {
        Developer developer = findDeveloperOrThrow(developerId);

        String email = normalizeEmail(request.getEmail());
        String phoneNumber = request.getPhoneNumber().trim();
        checkEmailNotTakenByOther(email, developerId);
        checkPhoneNotTakenByOther(phoneNumber, developerId);

        developerMapper.applyFullUpdate(developer, request);
        developer.replaceSkills(skillResolver.resolve(request.getSkills()));

        // saveAndFlush triggers @PreUpdate so the response carries the new updatedAt.
        return developerMapper.toResponse(developerRepository.saveAndFlush(developer));
    }

    @Override
    @Transactional
    public DeveloperResponseDTO updateDeveloper(Long developerId, PatchDeveloperRequestDTO request) {
        Developer developer = findDeveloperOrThrow(developerId);

        if (request.getEmail() != null && !request.getEmail().isBlank()) {
            checkEmailNotTakenByOther(normalizeEmail(request.getEmail()), developerId);
        }
        if (request.getPhoneNumber() != null && !request.getPhoneNumber().isBlank()) {
            checkPhoneNotTakenByOther(request.getPhoneNumber().trim(), developerId);
        }

        developerMapper.applyPatch(developer, request);
        if (request.getSkills() != null) {
            developer.replaceSkills(skillResolver.resolve(request.getSkills()));
        }

        return developerMapper.toResponse(developerRepository.saveAndFlush(developer));
    }

    // --- helpers --------------------------------------------------------------

    private Developer findDeveloperOrThrow(Long developerId) {
        return developerRepository.findById(developerId)
                .orElseThrow(() -> new ResourceNotFoundException("Developer", "id", developerId));
    }

    private void checkEmailNotTakenByOther(String email, Long developerId) {
        if (developerRepository.existsByEmailAndDeveloperIdNot(email, developerId)) {
            throw new DuplicateResourceException("Developer", "email", email);
        }
    }

    private void checkPhoneNotTakenByOther(String phoneNumber, Long developerId) {
        if (developerRepository.existsByPhoneNumberAndDeveloperIdNot(phoneNumber, developerId)) {
            throw new DuplicateResourceException("Developer", "phoneNumber", phoneNumber);
        }
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
