package com.elco.repository;

import com.elco.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);
    Optional<User> findByEmail(String email);
    boolean existsByUsername(String username);
    boolean existsByEmail(String email);

    @Query("SELECT u FROM User u WHERE u.managerId = :managerId AND u.active = true")
    List<User> findByManagerId(@Param("managerId") Long managerId);

    @Query("SELECT u FROM User u WHERE u.department = :dept AND u.active = true")
    Page<User> findByDepartment(@Param("dept") String department, Pageable pageable);

    @Query("SELECT u FROM User u JOIN u.roles r WHERE r.name = :roleName")
    List<User> findByRoleName(@Param("roleName") String roleName);

    // ── US10 AC2: Filter by location, orgUnit (project), with managerId scope ─

    /**
     * Team members with optional location and orgUnit (project) filters.
     * All three filters combined with AND — null = no filter applied.
     */
    @Query("""
        SELECT u FROM User u
        WHERE u.managerId = :managerId
          AND u.active = true
          AND (:location IS NULL OR u.location = :location)
          AND (:orgUnit  IS NULL OR u.orgUnit  = :orgUnit)
        """)
    List<User> findTeamMembersFiltered(
        @Param("managerId") Long managerId,
        @Param("location")  String location,
        @Param("orgUnit")   String orgUnit
    );

    /** Distinct locations of a manager's team — for filter drop-down. */
    @Query("""
        SELECT DISTINCT u.location FROM User u
        WHERE u.managerId = :managerId AND u.active = true AND u.location IS NOT NULL
        """)
    List<String> findDistinctLocationsForManager(@Param("managerId") Long managerId);

    /** Distinct org units (projects) of a manager's team — for filter drop-down. */
    @Query("""
        SELECT DISTINCT u.orgUnit FROM User u
        WHERE u.managerId = :managerId AND u.active = true AND u.orgUnit IS NOT NULL
        """)
    List<String> findDistinctOrgUnitsForManager(@Param("managerId") Long managerId);
}
