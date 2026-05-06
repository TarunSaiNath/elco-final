package com.elco.service;

import com.elco.dto.course.CourseDTO;
import com.elco.dto.skill.AddSkillRequest;
import com.elco.dto.skill.SkillDTO;
import com.elco.dto.skill.SkillGapDTO;
import com.elco.entity.Skill;
import com.elco.entity.User;
import com.elco.entity.UserSkill;
import com.elco.entity.enums.EventType;
import com.elco.entity.enums.ProficiencyLevel;
import com.elco.exception.BusinessException;
import com.elco.exception.ResourceNotFoundException;
import com.elco.mapper.CourseMapper;
import com.elco.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SkillService {

    private final SkillRepository skillRepository;
    private final UserSkillRepository userSkillRepository;
    private final RoleSkillRepository roleSkillRepository;
    private final UserRepository userRepository;
    private final CourseRepository courseRepository;
    private final LearningEventService eventService;

    public List<SkillDTO> getAllSkills() {
        return skillRepository.findAll().stream()
                .map(s -> SkillDTO.builder()
                        .id(s.getId()).name(s.getName())
                        .category(s.getCategory()).description(s.getDescription())
                        .build())
                .collect(Collectors.toList());
    }

    public List<SkillDTO> getUserSkills(Long userId) {
        return userSkillRepository.findByUserId(userId).stream()
                .map(us -> SkillDTO.builder()
                        .id(us.getSkill().getId())
                        .name(us.getSkill().getName())
                        .category(us.getSkill().getCategory())
                        .description(us.getSkill().getDescription())
                        .userProficiency(us.getProficiencyLevel())
                        .build())
                .collect(Collectors.toList());
    }

    @Transactional
    public SkillDTO addUserSkill(Long userId, AddSkillRequest req) {
        if (userSkillRepository.existsByUserIdAndSkillId(userId, req.getSkillId())) {
            throw new BusinessException("User already has this skill. Update proficiency instead.");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        Skill skill = skillRepository.findById(req.getSkillId())
                .orElseThrow(() -> new ResourceNotFoundException("Skill", "id", req.getSkillId()));

        UserSkill userSkill = new UserSkill();
        userSkill.setUser(user);
        userSkill.setSkill(skill);
        userSkill.setProficiencyLevel(req.getProficiencyLevel());
        userSkill.setAcquiredDate(LocalDate.now());
        userSkillRepository.save(userSkill);

        eventService.logEvent(userId, EventType.SKILL_ACQUIRED, null, null,
                "Skill added: " + skill.getName() + " at " + req.getProficiencyLevel());

        return SkillDTO.builder()
                .id(skill.getId()).name(skill.getName())
                .category(skill.getCategory()).description(skill.getDescription())
                .userProficiency(req.getProficiencyLevel())
                .build();
    }

    public SkillGapDTO getSkillGap(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        String jobTitle = user.getJobTitle() != null ? user.getJobTitle() : "General";

        Map<Long, ProficiencyLevel> userSkillMap = userSkillRepository.findByUserId(userId).stream()
                .collect(Collectors.toMap(us -> us.getSkill().getId(), UserSkill::getProficiencyLevel));

        List<com.elco.entity.RoleSkill> requiredSkills = roleSkillRepository.findByRoleName(jobTitle);

        List<SkillDTO> acquired = new ArrayList<>();
        List<SkillDTO> missing = new ArrayList<>();
        List<SkillDTO> partial = new ArrayList<>();

        for (var rs : requiredSkills) {
            Skill skill = rs.getSkill();
            ProficiencyLevel userLevel = userSkillMap.get(skill.getId());

            SkillDTO dto = SkillDTO.builder()
                    .id(skill.getId()).name(skill.getName())
                    .category(skill.getCategory()).description(skill.getDescription())
                    .requiredLevel(rs.getRequiredLevel())
                    .userProficiency(userLevel)
                    .build();

            if (userLevel == null) {
                missing.add(dto);
            } else if (userLevel.ordinal() >= rs.getRequiredLevel().ordinal()) {
                acquired.add(dto);
            } else {
                partial.add(dto);
            }
        }

        List<Long> missingSkillIds = missing.stream().map(SkillDTO::getId).collect(Collectors.toList());
        List<CourseDTO> recommended = missingSkillIds.isEmpty()
                ? List.of()
                : courseRepository.findBySkillsTaughtIds(missingSkillIds).stream()
                        .map(CourseMapper::toDTO).collect(Collectors.toList());

        int total = requiredSkills.size();
        int acquiredCount = acquired.size();
        double pct = total == 0 ? 100.0 : (acquiredCount * 100.0) / total;

        return SkillGapDTO.builder()
                .userId(userId)
                .userName(user.getFullName())
                .jobTitle(jobTitle)
                .acquiredSkills(acquired)
                .missingSkills(missing)
                .partialSkills(partial)
                .recommendedCourses(recommended)
                .totalRequired(total)
                .totalAcquired(acquiredCount)
                .gapCount(missing.size() + partial.size())
                .completionPercentage(pct)
                .build();
    }

    @Transactional
    public Skill createSkill(String name, String category, String description) {
        if (skillRepository.findByNameIgnoreCase(name).isPresent()) {
            throw new BusinessException("Skill already exists: " + name);
        }
        Skill skill = new Skill();
        skill.setName(name);
        skill.setCategory(category);
        skill.setDescription(description);
        return skillRepository.save(skill);
    }
}
