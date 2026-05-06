package com.elco.entity;

import com.elco.entity.enums.AlternativeFormatType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * US12 AC2: Alternative format storage per course.
 *
 * Each record holds one alternative format asset for a course:
 * a transcript, closed-caption file, audio description, etc.
 * The actual content is stored as text (for transcripts / captions)
 * or as an external URL (for video / Braille files).
 */
@Entity
@Table(name = "course_alternative_formats", indexes = {
    @Index(name = "idx_alt_fmt_course", columnList = "course_id"),
    @Index(name = "idx_alt_fmt_type",   columnList = "format_type")
})
@Getter
@Setter
@NoArgsConstructor
public class AlternativeFormat extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @Enumerated(EnumType.STRING)
    @Column(name = "format_type", nullable = false, length = 30)
    private AlternativeFormatType formatType;

    /** Human-readable label, e.g. "Module 2 Transcript – English". */
    @Column(name = "label", nullable = false, length = 200)
    private String label;

    /** Language / locale, e.g. "en", "fr", "ar". */
    @Column(name = "language", length = 10)
    private String language = "en";

    /**
     * Inline text content (for TRANSCRIPT, CLOSED_CAPTIONS in SRT/VTT format,
     * EASY_READ, BRAILLE_READY).
     * Null when the format is delivered via externalUrl.
     */
    @Lob
    @Column(name = "content")
    private String content;

    /**
     * External URL for hosted assets (AUDIO_DESCRIPTION video, SIGN_LANGUAGE video,
     * or a hosted caption file).
     */
    @Column(name = "external_url", length = 1000)
    private String externalUrl;

    /** File size in bytes — informational. */
    @Column(name = "file_size_bytes")
    private Long fileSizeBytes;

    /** MIME type, e.g. "text/vtt", "text/plain", "video/mp4". */
    @Column(name = "mime_type", length = 100)
    private String mimeType;

    @Column(name = "uploaded_by", length = 100)
    private String uploadedBy;

    /** True = visible in the learner-facing course page. */
    @Column(name = "active")
    private boolean active = true;
}
