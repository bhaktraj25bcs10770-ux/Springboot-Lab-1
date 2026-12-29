package com.devconnect.DevConnect.service;

import com.devconnect.DevConnect.model.Skill;
import com.devconnect.DevConnect.repository.SkillRepository;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Resolves skill names sent by clients into managed Skill entities through SkillRepository.
 * Matching is case-insensitive; names are de-duplicated; unknown skills are created with
 * the category "General". Runs inside the calling service's transaction.
 */
@Component
public class SkillResolver {

    static final String DEFAULT_CATEGORY = "General";

    private final SkillRepository skillRepository;

    public SkillResolver(SkillRepository skillRepository) {
        this.skillRepository = skillRepository;
    }

    public List<Skill> resolve(List<String> skillNames) {
        List<Skill> resolved = new ArrayList<>();
        if (skillNames == null) {
            return resolved;
        }

        Map<String, String> unique = new LinkedHashMap<>();
        for (String raw : skillNames) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String name = raw.trim();
            unique.putIfAbsent(name.toLowerCase(Locale.ROOT), name);
        }

        for (String name : unique.values()) {
            Skill skill = skillRepository.findFirstByNameIgnoreCase(name)
                    .orElseGet(() -> skillRepository.save(new Skill(name, DEFAULT_CATEGORY)));
            resolved.add(skill);
        }
        return resolved;
    }
}
