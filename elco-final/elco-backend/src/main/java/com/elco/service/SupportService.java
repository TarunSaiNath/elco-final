package com.elco.service;

import com.elco.common.PagedResponse;
import com.elco.dto.support.CaseCommentDTO;
import com.elco.dto.support.CreateCaseRequest;
import com.elco.dto.support.SupportCaseDTO;
import com.elco.entity.CaseComment;
import com.elco.entity.SupportCase;
import com.elco.entity.User;
import com.elco.entity.enums.CaseStatus;
import com.elco.exception.BusinessException;
import com.elco.exception.ResourceNotFoundException;
import com.elco.mapper.SupportMapper;
import com.elco.repository.SupportCaseRepository;
import com.elco.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class SupportService {

    private final SupportCaseRepository supportCaseRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    @Transactional
    public SupportCaseDTO createCase(Long userId, CreateCaseRequest req) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        SupportCase sc = new SupportCase();
        sc.setUser(user);
        sc.setTitle(req.getTitle());
        sc.setDescription(req.getDescription());
        sc.setPriority(req.getPriority());
        sc.setCategory(req.getCategory());
        sc.setStatus(CaseStatus.OPEN);
        sc.setCaseNumber(generateCaseNumber());

        SupportCase saved = supportCaseRepository.save(sc);
        auditService.log("CREATE_CASE", "SupportCase", String.valueOf(saved.getId()),
                "Support case created by user " + userId);

        return SupportMapper.toDTO(saved);
    }

    public PagedResponse<SupportCaseDTO> getUserCases(Long userId, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<SupportCase> cases = supportCaseRepository.findByUserId(userId, pageable);
        return PagedResponse.from(cases.map(SupportMapper::toDTO));
    }

    public PagedResponse<SupportCaseDTO> getAllCases(CaseStatus status, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<SupportCase> cases = status != null
                ? supportCaseRepository.findByStatus(status, pageable)
                : supportCaseRepository.findAll(pageable);
        return PagedResponse.from(cases.map(SupportMapper::toDTO));
    }

    public PagedResponse<SupportCaseDTO> getTeamCases(Long managerId, CaseStatus status, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<SupportCase> cases = supportCaseRepository.findByUserManagerId(managerId, status, pageable);
        return PagedResponse.from(cases.map(SupportMapper::toDTO));
    }

    public SupportCaseDTO getCaseById(Long id) {
        return SupportMapper.toDTO(supportCaseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("SupportCase", "id", id)));
    }

    @Transactional
    public SupportCaseDTO addComment(Long caseId, Long authorId, String content, boolean internal) {
        SupportCase sc = supportCaseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("SupportCase", "id", caseId));
        User author = userRepository.findById(authorId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", authorId));

        CaseComment comment = new CaseComment();
        comment.setSupportCase(sc);
        comment.setAuthor(author);
        comment.setContent(content);
        comment.setInternal(internal);

        sc.getComments().add(comment);

        if (sc.getStatus() == CaseStatus.OPEN) {
            sc.setStatus(CaseStatus.IN_PROGRESS);
        }

        return SupportMapper.toDTO(supportCaseRepository.save(sc));
    }

    @Transactional
    public SupportCaseDTO resolveCase(Long caseId, String resolutionNotes, Long resolverId) {
        SupportCase sc = supportCaseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("SupportCase", "id", caseId));
        if (sc.getStatus() == CaseStatus.CLOSED) {
            throw new BusinessException("Case is already closed");
        }
        sc.setStatus(CaseStatus.RESOLVED);
        sc.setResolvedAt(LocalDateTime.now());
        sc.setResolutionNotes(resolutionNotes);

        auditService.log("RESOLVE_CASE", "SupportCase", String.valueOf(caseId),
                "Resolved by user " + resolverId);

        return SupportMapper.toDTO(supportCaseRepository.save(sc));
    }

    @Transactional
    public SupportCaseDTO assignCase(Long caseId, Long assigneeId) {
        SupportCase sc = supportCaseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("SupportCase", "id", caseId));
        User assignee = userRepository.findById(assigneeId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", assigneeId));
        sc.setAssignedTo(assignee);
        sc.setStatus(CaseStatus.IN_PROGRESS);
        return SupportMapper.toDTO(supportCaseRepository.save(sc));
    }

    private String generateCaseNumber() {
        String date = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String unique = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        return "CS-" + date + "-" + unique;
    }
}
