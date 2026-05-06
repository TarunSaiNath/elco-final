package com.elco.service;

import com.elco.entity.LearningEvent;
import com.elco.entity.User;
import com.elco.entity.enums.EventType;
import com.elco.repository.LearningEventRepository;
import com.elco.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class LearningEventService {

    private final LearningEventRepository eventRepository;
    private final UserRepository userRepository;

    @Async
    public void logEvent(Long userId, EventType eventType, Long courseId, Long sessionId, String metadata) {
        try {
            User user = userRepository.findById(userId).orElse(null);
            if (user == null) return;

            LearningEvent event = new LearningEvent();
            event.setUser(user);
            event.setEventType(eventType);
            event.setCourseId(courseId);
            event.setSessionId(sessionId);
            event.setMetadata(metadata);
            eventRepository.save(event);
        } catch (Exception e) {
            log.error("Failed to log learning event for user {}: {}", userId, e.getMessage());
        }
    }
}
