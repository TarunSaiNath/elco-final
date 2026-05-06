package com.elco.repository;

import com.elco.entity.RoleSkill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RoleSkillRepository extends JpaRepository<RoleSkill, Long> {

    List<RoleSkill> findByRoleName(String roleName);

    @Query("SELECT rs.skill.id FROM RoleSkill rs WHERE rs.roleName = :roleName")
    List<Long> findSkillIdsByRoleName(@Param("roleName") String roleName);

    boolean existsByRoleNameAndSkillId(String roleName, Long skillId);
}
