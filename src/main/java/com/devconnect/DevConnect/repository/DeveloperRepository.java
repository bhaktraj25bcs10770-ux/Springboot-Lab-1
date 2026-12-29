package com.devconnect.DevConnect.repository;

import com.devconnect.DevConnect.model.Developer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DeveloperRepository extends JpaRepository<Developer, Long> {

    // --- Methods Inherited from JpaRepository ---------------------------------
    // Developer save(Developer developer)        -> INSERT or UPDATE
    // Optional<Developer> findById(Long id)      -> SELECT WHERE id = ?
    // List<Developer> findAll()                  -> SELECT * FROM developers
    // Page<Developer> findAll(Pageable pageable) -> paginated SELECT
    // boolean existsById(Long id)                -> SELECT COUNT WHERE id = ?

    // --- Derived Query Methods ------------------------------------------------

    /** SELECT * FROM developers WHERE developer_email = ? */
    Optional<Developer> findByEmail(String email);

    /** SELECT * FROM developers WHERE developer_phone_number = ? */
    Optional<Developer> findByPhoneNumber(String phoneNumber);

    /** Duplicate check on create. */
    boolean existsByEmail(String email);

    /** Duplicate check on create. */
    boolean existsByPhoneNumber(String phoneNumber);

    /** Duplicate check on update: is the email used by ANOTHER developer? */
    boolean existsByEmailAndDeveloperIdNot(String email, Long developerId);

    /** Duplicate check on update: is the phone number used by ANOTHER developer? */
    boolean existsByPhoneNumberAndDeveloperIdNot(String phoneNumber, Long developerId);

    /**
     * Custom JPQL query for skill-based search.
     * JPQL uses entity/property names (Developer, skills, name), not table/column names.
     *
     *   - JOIN walks the Developer.skills many-to-many relationship
     *   - LOWER(...) makes the match case-insensitive
     *   - DISTINCT removes duplicate developers produced by the collection join
     */
    @Query("SELECT DISTINCT d FROM Developer d JOIN d.skills s " +
            "WHERE LOWER(s.name) = LOWER(:skillName) ORDER BY d.name")
    List<Developer> findDistinctBySkillName(@Param("skillName") String skillName);
}
