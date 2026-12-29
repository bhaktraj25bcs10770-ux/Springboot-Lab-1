package com.devconnect.DevConnect.repository;

import com.devconnect.DevConnect.model.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProjectRepository extends JpaRepository<Project, Long> {

    /**
     * Derived query - duplicate rule: one owner cannot have two projects with the same title.
     * Property path: owner.developerId + projectTitle (case-insensitive).
     */
    boolean existsByOwnerDeveloperIdAndProjectTitleIgnoreCase(Long ownerId, String projectTitle);

    /** Same rule on update, ignoring the project being updated. */
    boolean existsByOwnerDeveloperIdAndProjectTitleIgnoreCaseAndProjectIdNot(
            Long ownerId, String projectTitle, Long projectId);

    /**
     * Skill search over the Project.techStack many-to-many relationship.
     * DISTINCT avoids duplicate projects from the collection join.
     */
    @Query("SELECT DISTINCT p FROM Project p JOIN p.techStack s " +
            "WHERE LOWER(s.name) = LOWER(:skillName) ORDER BY p.projectId")
    List<Project> findDistinctByTechStackSkillName(@Param("skillName") String skillName);

    /**
     * Projects a developer is involved in, using the model's relationships:
     *   - Project.owner            (projects the developer owns)
     *   - Project.members -> ProjectMember.developer (projects the developer is a member of)
     * LEFT JOIN keeps owned projects without members; DISTINCT removes the duplicate row
     * produced when the owner is also listed as a member.
     */
    @Query("SELECT DISTINCT p FROM Project p LEFT JOIN p.members m " +
            "WHERE p.owner.developerId = :developerId " +
            "OR m.developer.developerId = :developerId " +
            "ORDER BY p.projectId")
    List<Project> findAllByDeveloperId(@Param("developerId") Long developerId);
}
