// ═══════════════════════════════════════════════
// ELCO - TypeScript Type Definitions
// ═══════════════════════════════════════════════

export interface ApiResponse<T> {
  success: boolean;
  message?: string;
  data: T;
  error?: string;
  timestamp?: string;
}

export interface PagedResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
  first: boolean;
  /** US01: related courses returned when a synonym is detected */
  relatedCourses?: T[];
}

// ── Auth ────────────────────────────────────────
export interface LoginRequest {
  usernameOrEmail: string;
  password: string;
}

export interface LoginResponse {
  accessToken: string;
  tokenType: string;
  userId: number;
  username: string;
  email: string;
  fullName: string;
  roles: string[];
}

// ── Course ──────────────────────────────────────
export type CourseStatus = "DRAFT" | "UNDER_REVIEW" | "PUBLISHED" | "ARCHIVED";
/** US01: delivery modality */
export type CourseModality = "SELF_PACED" | "ILT" | "VILT";
/** US01: difficulty level */
export type CourseLevel = "BEGINNER" | "INTERMEDIATE" | "ADVANCED";

export interface Course {
  id: number;
  title: string;
  description: string;
  category: string;
  durationHours: number;
  status: CourseStatus;
  cost: number;
  mandatory: boolean;
  mandatoryForRoles?: string;
  version: string;
  thumbnailUrl?: string;
  instructorName?: string;
  instructorId?: number;
  skillsTaught: string[];
  createdAt: string;
  updatedAt: string;
  createdBy?: string;
  // ── US01 new fields ──────────────────────────
  modality?: CourseModality;
  level?: CourseLevel;
  rating?: number;
  ratingCount?: number;
  prerequisites?: string;
  hasCertification?: boolean;
  /** Populated for ILT/VILT courses only */
  nextSessionDate?: string;
  reviewNotes?: string;
  reviewedBy?: string;
  endOfLifeDate?: string;
  currentVersionNumber?: number;
}

// ── Session ─────────────────────────────────────
export type SessionStatus =
  | "SCHEDULED"
  | "IN_PROGRESS"
  | "COMPLETED"
  | "CANCELLED";

export interface CourseSession {
  id: number;
  courseId: number;
  courseTitle: string;
  instructorId?: number;
  instructorName?: string;
  /** US08 AC1 */
  templateId?: number;
  templateName?: string;
  startDate: string;
  endDate: string;
  location?: string;
  virtual: boolean;
  virtualLink?: string;
  capacity: number;
  enrolledCount: number;
  availableSeats: number;
  status: SessionStatus;
  notes?: string;
  /** US08 AC1 */
  agenda?: string;
  materials?: string;
  /** US08 AC2 */
  attendanceCode?: string;
  attendanceCodeExpiresAt?: string;
  /** US08 AC3 */
  surveySent: boolean;
  surveySentAt?: string;
  avgSurveyRating?: number;
  surveyResponseCount?: number;
  createdAt: string;
}

// ── US08 AC1: Session Templates ─────────────────
export interface SessionTemplate {
  id: number;
  name: string;
  description?: string;
  agenda?: string;
  materials?: string;
  defaultCapacity?: number;
  defaultDurationHours?: number;
  virtual: boolean;
  defaultLocation?: string;
  notes?: string;
  active: boolean;
  createdAt: string;
  createdBy?: string;
}

export interface CreateSessionTemplateRequest {
  name: string;
  description?: string;
  agenda?: string;
  materials?: string;
  defaultCapacity?: number;
  defaultDurationHours?: number;
  virtual?: boolean;
  defaultLocation?: string;
  notes?: string;
}

// ── US08 AC2: Attendance ─────────────────────────
export type AttendanceStatus =
  | "PRESENT"
  | "LATE"
  | "ABSENT"
  | "NO_SHOW"
  | "EXCUSED";

export interface AttendanceRecord {
  id: number;
  sessionId: number;
  userId: number;
  userName: string;
  userEmail: string;
  status: AttendanceStatus;
  checkedInAt?: string;
  qrCodeUsed?: string;
  notes?: string;
}

export interface MarkAttendanceRequest {
  userId: number;
  status: AttendanceStatus;
  notes?: string;
}

// ── US08 AC3: Surveys ────────────────────────────
export interface SurveyResult {
  sessionId: number;
  sessionTitle: string;
  responseCount: number;
  avgOverallRating: number;
  avgContentRating: number;
  avgInstructorRating: number;
  avgPaceRating: number;
  wouldRecommendCount: number;
  openFeedbacks: string[];
}

export interface SurveySubmitRequest {
  surveyToken: string;
  overallRating: number;
  contentRating?: number;
  instructorRating?: number;
  paceRating?: number;
  wouldRecommend?: boolean;
  openFeedback?: string;
}

// ── Enrollment ──────────────────────────────────
export type EnrollmentStatus =
  | "ENROLLED"
  | "WAITLISTED"
  | "COMPLETED"
  | "CANCELLED"
  | "NO_SHOW";

export interface Enrollment {
  id: number;
  userId: number;
  userName: string;
  userEmail: string;
  sessionId: number;
  courseId: number;
  courseTitle: string;
  sessionStartDate: string;
  sessionEndDate: string;
  sessionLocation?: string;
  status: EnrollmentStatus;
  enrolledAt: string;
  completedAt?: string;
  completionScore?: number;
  feedback?: string;
  waitlistPosition?: number;
}

// ── Certification ────────────────────────────────
export type CertificationStatus = "ACTIVE" | "EXPIRED" | "REVOKED";

export interface Certification {
  id: number;
  userId: number;
  userName: string;
  courseId: number;
  courseTitle: string;
  certificateNumber: string;
  issuedDate: string;
  expiryDate?: string;
  status: CertificationStatus;
  score?: number;
  issuer: string;
  renewalCount: number;
  expired: boolean;
  createdAt: string;
}

// ── Skill ────────────────────────────────────────
export type ProficiencyLevel =
  | "BEGINNER"
  | "INTERMEDIATE"
  | "ADVANCED"
  | "EXPERT";

export interface Skill {
  id: number;
  name: string;
  category: string;
  description?: string;
  userProficiency?: ProficiencyLevel;
  requiredLevel?: ProficiencyLevel;
}

export interface SkillGap {
  userId: number;
  userName: string;
  jobTitle: string;
  acquiredSkills: Skill[];
  missingSkills: Skill[];
  partialSkills: Skill[];
  recommendedCourses: Course[];
  totalRequired: number;
  totalAcquired: number;
  gapCount: number;
  completionPercentage: number;
}

// ── Learning Path ────────────────────────────────
export interface LearningPathItem {
  id: number;
  orderIndex: number;
  mandatory: boolean;
  course: Course;
}

/** US03: approval workflow states */
export type LearningPathApprovalStatus =
  | "DRAFT"
  | "PENDING_REVIEW"
  | "APPROVED"
  | "REJECTED";

export interface LearningPath {
  id: number;
  name: string;
  description?: string;
  targetRole?: string;
  estimatedHours?: number;
  active: boolean;
  createdByName?: string;
  items: LearningPathItem[];
  createdAt: string;
  approvalStatus?: LearningPathApprovalStatus;
  approvedByName?: string;
  pathVersion?: number;
  deadline?: string;
  completionPercentage?: number;
  completedItemCount?: number;
}

// ── Support ──────────────────────────────────────
export type CaseStatus = "OPEN" | "IN_PROGRESS" | "RESOLVED" | "CLOSED";
export type Priority = "LOW" | "MEDIUM" | "HIGH" | "CRITICAL";

export interface CaseComment {
  id: number;
  authorId: number;
  authorName: string;
  content: string;
  internal: boolean;
  createdAt: string;
}

export interface SupportCase {
  id: number;
  caseNumber: string;
  userId: number;
  userName: string;
  title: string;
  description: string;
  status: CaseStatus;
  priority: Priority;
  category?: string;
  assignedToId?: number;
  assignedToName?: string;
  resolvedAt?: string;
  resolutionNotes?: string;
  comments: CaseComment[];
  createdAt: string;
  updatedAt: string;
}

// ── Dashboard ────────────────────────────────────
export interface TeamStats {
  teamSize: number;
  teamEnrollments: number;
  teamCompletions: number;
  teamCertifications: number;
  teamCompletionRate: number;
  teamCertificationRate: number;
}

export interface Dashboard {
  userId: number;
  userName: string;
  totalEnrollments: number;
  activeEnrollments: number;
  completedCourses: number;
  waitlistedCourses: number;
  activeCertifications: number;
  expiringSoonCertifications: number;
  totalSkills: number;
  skillGapCount: number;
  upcomingEnrollments: Enrollment[];
  recentCertifications: Certification[];
  teamStats?: TeamStats;
}

// ── KPI ──────────────────────────────────────────
export interface CourseKpi {
  courseId: number;
  courseTitle: string;
  enrollmentCount: number;
  completionCount: number;
  completionRate: number;
}

export interface Kpi {
  totalUsers: number;
  totalCourses: number;
  totalSessions: number;
  totalEnrollments: number;
  totalCompletions: number;
  totalCertifications: number;
  enrollmentRate: number;
  completionRate: number;
  certificationRate: number;
  enrollmentsThisMonth: number;
  completionsThisMonth: number;
  certificationsThisMonth: number;
  totalCostThisYear: number;
  avgCostPerLearner: number;
  openSupportCases: number;
  costByDepartment: Record<string, number>;
  topCourses: CourseKpi[];
}

// ── Auth Context ─────────────────────────────────
export type ComplianceRecurrence = "NONE" | "ANNUAL" | "QUARTERLY";
export type ComplianceStatusValue =
  | "PENDING"
  | "COMPLIANT"
  | "NON_COMPLIANT"
  | "WAIVED";

export interface MandatoryAssignment {
  id: number;
  courseId: number;
  courseTitle: string;
  targetOrgUnit?: string;
  targetRole?: string;
  targetLocation?: string;
  recurrence: ComplianceRecurrence;
  recurrenceAnchor: string;
  gracePeriodDays: number;
  currentCycleStart?: string;
  currentCycleDue?: string;
  currentCycleDeadline?: string;
  active: boolean;
  notes?: string;
  createdAt?: string;
  totalUsersInScope: number;
  compliantCount: number;
  nonCompliantCount: number;
  pendingCount: number;
}

export interface CreateMandatoryAssignmentRequest {
  courseId: number;
  targetOrgUnit?: string;
  targetRole?: string;
  targetLocation?: string;
  recurrence: ComplianceRecurrence;
  recurrenceAnchor?: string;
  gracePeriodDays: number;
  notes?: string;
}

export interface ComplianceRecord {
  id: number;
  userId: number;
  userName: string;
  userEmail: string;
  department?: string;
  orgUnit?: string;
  location?: string;
  managerName?: string;
  assignmentId: number;
  courseId: number;
  courseTitle: string;
  recurrence: ComplianceRecurrence;
  status: ComplianceStatusValue;
  cycleStart?: string;
  cycleDue?: string;
  cycleDeadline?: string;
  completedAt?: string;
  completionScore?: number;
  waiverNote?: string;
  signatureToken?: string;
  createdAt?: string;
}

export interface ComplianceOrgGroup {
  orgUnit: string;
  total: number;
  compliant: number;
  nonCompliant: number;
  pending: number;
  complianceRate: number;
}

export interface ComplianceManagerGroup {
  managerId: number;
  managerName: string;
  total: number;
  compliant: number;
  nonCompliant: number;
  pending: number;
  complianceRate: number;
}

export interface NonComplianceSummary {
  totalAssignments: number;
  totalUsersInScope: number;
  compliantCount: number;
  nonCompliantCount: number;
  pendingCount: number;
  overallComplianceRate: number;
  byOrgUnit: ComplianceOrgGroup[];
  byManager: ComplianceManagerGroup[];
  nonCompliantRecords: ComplianceRecord[];
}

export interface AuthUser {
  userId: number;
  username: string;
  email: string;
  fullName: string;
  roles: string[];
  token: string;
}

// ═══════════════════════════════════════════════════════════════════════════
// US16 — Data Retention & Privacy types
// Append these to your existing src/types/index.ts
// ═══════════════════════════════════════════════════════════════════════════

export type DataType =
  | "AUDIT_LOGS"
  | "ENROLLMENTS"
  | "CERTIFICATIONS"
  | "SUPPORT_CASES"
  | "ASSESSMENT_RESULTS"
  | "PII_USER_DATA";

// ── US16 AC1: Retention Policies ─────────────────────────────────────────────
export interface RetentionPolicy {
  id: number;
  dataType: DataType;
  retentionDays: number;
  autoPurgeEnabled: boolean;
  description?: string;
  lastPurgeRunAt?: string;
  lastPurgeCount?: number;
  updatedByName?: string;
  updatedAt?: string;
}

export interface UpdateRetentionPolicyRequest {
  retentionDays: number;
  autoPurgeEnabled: boolean;
  description?: string;
}

export interface PurgeReport {
  dataType: DataType;
  retentionDays: number;
  recordsEligible: number;
  recordsPurged: number;
  dryRun: boolean;
  message: string;
  runAt: string;
}

// ── US16 AC2: Data Subject Requests ──────────────────────────────────────────
export type DsrType = "ACCESS" | "ERASURE" | "RECTIFICATION" | "PORTABILITY";
export type DsrStatus =
  | "PENDING"
  | "IN_REVIEW"
  | "COMPLETED"
  | "REJECTED"
  | "OVERDUE";

export interface DataSubjectRequest {
  id: number;
  subjectUserId: number;
  subjectEmail: string;
  subjectName: string;
  requestType: DsrType;
  status: DsrStatus;
  reason?: string;
  resolutionNotes?: string;
  legalHold: boolean;
  processedBy?: string;
  submittedAt: string;
  processedAt?: string;
  dueDate?: string;
  overdue: boolean;
  /** Only present for completed ACCESS requests */
  exportedData?: string;
}

export interface CreateDsrRequest {
  subjectUserId?: number;
  requestType: DsrType;
  reason?: string;
}

export interface ProcessDsrRequest {
  status: DsrStatus;
  resolutionNotes?: string;
}

// ── US16 AC3: Breach Alerts ───────────────────────────────────────────────────
export interface BreachAlert {
  id: number;
  dataType: DataType;
  recordCount: number;
  policyRetentionDays: number;
  oldestRecordDate?: string;
  description: string;
  resolved: boolean;
  resolvedAt?: string;
  resolvedBy?: string;
  resolutionAction?: string;
  createdAt: string;
}

export interface ResolveBreachRequest {
  resolutionAction: string;
}

// ── Privacy Dashboard ─────────────────────────────────────────────────────────
export interface PrivacyDashboard {
  totalPolicies: number;
  autoPurgeEnabledCount: number;
  openDsrCount: number;
  overdueDsrCount: number;
  unresolvedBreachCount: number;
  usersOnLegalHold: number;
  policies: RetentionPolicy[];
  activeBreaches: BreachAlert[];
  recentDsrs: DataSubjectRequest[];
}

// ═══════════════════════════════════════════════════════════════════════════
// US14 AC3 — ROI types  (append these to your src/types/index.ts)
// ═══════════════════════════════════════════════════════════════════════════

export type RoiTier = "EXCELLENT" | "GOOD" | "FAIR" | "POOR";

export interface CourseRoi {
  courseId: number;
  courseTitle: string;
  category: string;

  // Cost side
  totalCost: number;
  costPerLearner: number;
  costPerCompletion: number;

  // KPI side
  enrollmentCount: number;
  completionCount: number;
  completionRate: number;
  certificationCount: number;
  certificationRate: number;
  avgCompletionScore: number;
  avgSurveyRating?: number;

  // ROI output
  roiIndex: number;
  roiTier: RoiTier;
  estimatedValueGenerated: number;
  roiPercent: number;
}

export interface RoiSummary {
  year: number;

  // Investment
  totalTrainingCost: number;
  avgCostPerLearner: number;
  avgCostPerCompletion: number;

  // Portfolio KPIs
  totalLearners: number;
  totalEnrollments: number;
  totalCompletions: number;
  totalCertifications: number;
  overallCompletionRate: number;
  overallCertificationRate: number;
  avgRoiIndex: number;
  totalEstimatedValue: number;
  portfolioRoiPercent: number;

  // Breakdowns
  roiByDepartment: Record<string, number>;
  costByDepartment: Record<string, number>;
  completionRateByDepartment: Record<string, number>;
  roiByCategory: Record<string, number>;
  monthlySpend: Record<string, number>;

  // Per-course
  courseBreakdown: CourseRoi[];
  topRoiCourses: CourseRoi[];
  lowestRoiCourses: CourseRoi[];
}
// ═══════════════════════════════════════════════════════════════════════════
// US12 — Accessibility & Alternative Formats types
// Append these to your existing src/types/index.ts
// ═══════════════════════════════════════════════════════════════════════════

export type WcagLevel = "A" | "AA" | "AAA";
export type AccessibilityCheckStatus =
  | "PASS"
  | "FAIL"
  | "WARNING"
  | "NOT_CHECKED";
export type AlternativeFormatType =
  | "TRANSCRIPT"
  | "CLOSED_CAPTIONS"
  | "AUDIO_DESCRIPTION"
  | "BRAILLE_READY"
  | "EASY_READ"
  | "SIGN_LANGUAGE";

// ── US12 AC1: WCAG Check ──────────────────────────────────────────────────────
export interface WcagCheckResult {
  courseId: number;
  courseTitle: string;
  achievedLevel?: WcagLevel;
  wcagAaCompliant: boolean;
  passCount: number;
  failCount: number;
  warningCount: number;
  totalChecks: number;
  compliancePercent: number;

  checkAltText: AccessibilityCheckStatus;
  checkCaptions: AccessibilityCheckStatus;
  checkTranscript: AccessibilityCheckStatus;
  checkColourContrast: AccessibilityCheckStatus;
  checkAdaptableContent: AccessibilityCheckStatus;
  checkKeyboardAccess: AccessibilityCheckStatus;
  checkPageTitles: AccessibilityCheckStatus;
  checkLanguageDeclared: AccessibilityCheckStatus;
  checkAssistiveTechCompat: AccessibilityCheckStatus;

  lastCheckedAt?: string;
  checkedBy?: string;
  auditorNotes?: string;
}

export interface RunWcagCheckRequest {
  checkAltText: AccessibilityCheckStatus;
  checkCaptions: AccessibilityCheckStatus;
  checkTranscript: AccessibilityCheckStatus;
  checkColourContrast: AccessibilityCheckStatus;
  checkAdaptableContent: AccessibilityCheckStatus;
  checkKeyboardAccess: AccessibilityCheckStatus;
  checkPageTitles: AccessibilityCheckStatus;
  checkLanguageDeclared: AccessibilityCheckStatus;
  checkAssistiveTechCompat: AccessibilityCheckStatus;
  auditorNotes?: string;
}

// ── US12 AC2: Alternative Formats ─────────────────────────────────────────────
export interface AlternativeFormat {
  id: number;
  courseId: number;
  courseTitle: string;
  formatType: AlternativeFormatType;
  label: string;
  language: string;
  content?: string;
  externalUrl?: string;
  fileSizeBytes?: number;
  mimeType?: string;
  active: boolean;
  uploadedBy?: string;
  createdAt: string;
}

export interface AddAlternativeFormatRequest {
  formatType: AlternativeFormatType;
  label: string;
  language?: string;
  content?: string;
  externalUrl?: string;
  mimeType?: string;
}

// ── US12 AC3: Accessibility Support Case ──────────────────────────────────────
export interface AccessibilityCaseRequest {
  courseId?: number;
  issueCategory: string;
  title: string;
  description: string;
  assistiveTechnology?: string;
  browser?: string;
}

// ── Platform Summary ──────────────────────────────────────────────────────────
export interface AccessibilitySummary {
  totalCourses: number;
  checkedCourses: number;
  wcagAaCompliantCourses: number;
  nonCompliantCourses: number;
  notCheckedCourses: number;
  overallComplianceRate: number;
  alternativeFormatCoverage: Record<string, number>;
  openAccessibilityCases: number;
  nonCompliantCoursesList: WcagCheckResult[];
}

// ═══════════════════════════════════════════════════════════════════════════
// US06 — Proctoring & Assessment Integrity types
// Append these to your existing src/types/index.ts
// (Replace any existing US06 section if you already added it)
// ═══════════════════════════════════════════════════════════════════════════

export type QuestionType =
  | "MULTIPLE_CHOICE"
  | "MULTI_SELECT"
  | "TRUE_FALSE"
  | "SHORT_ANSWER";
export type AttemptStatus =
  | "NOT_STARTED"
  | "IN_PROGRESS"
  | "SUBMITTED"
  | "GRADED"
  | "FLAGGED"
  | "INVALIDATED";
export type IncidentType =
  | "IDENTITY_MISMATCH"
  | "SUSPICIOUS_BEHAVIOUR"
  | "TIME_EXCEEDED"
  | "COPY_PASTE_DETECTED"
  | "MULTIPLE_SUBMISSIONS"
  | "ADMIN_REVIEW";

// ── Quiz ────────────────────────────────────────────────────────────────────
export interface Quiz {
  id: number;
  courseId: number;
  courseTitle: string;
  title: string;
  description?: string;
  timeLimitMinutes: number;
  questionsPerAttempt: number;
  passScorePercent: number;
  maxAttempts: number;
  randomiseOptions: boolean;
  grantsCertification: boolean;
  proctoringEnabled: boolean;
  active: boolean;
  totalQuestionsInBank: number;
  createdAt: string;
}

export interface CreateQuizRequest {
  courseId: number;
  title: string;
  description?: string;
  timeLimitMinutes: number;
  questionsPerAttempt: number;
  passScorePercent: number;
  maxAttempts: number;
  randomiseOptions: boolean;
  grantsCertification: boolean;
  proctoringEnabled: boolean;
}

// ── Questions ───────────────────────────────────────────────────────────────
export interface AnswerOption {
  id: number;
  optionText: string;
  correct: boolean;
  displayOrder: number;
}

export interface DeliveredOption {
  id: number;
  optionText: string;
  displayOrder: number;
}

export interface DeliveredQuestion {
  id: number;
  questionType: QuestionType;
  stem: string;
  points: number;
  options: DeliveredOption[];
}

export interface Question {
  id: number;
  quizId: number;
  questionType: QuestionType;
  stem: string;
  bankTag?: string;
  points: number;
  explanation?: string;
  active: boolean;
  options: AnswerOption[];
}

export interface CreateAnswerOptionRequest {
  optionText: string;
  correct: boolean;
  displayOrder: number;
}

export interface CreateQuestionRequest {
  questionType: QuestionType;
  stem: string;
  bankTag?: string;
  points: number;
  explanation?: string;
  options: CreateAnswerOptionRequest[];
}

// ── Attempts ─────────────────────────────────────────────────────────────────
export interface AttemptAnswerResult {
  questionId: number;
  questionStem: string;
  selectedOptionIds?: string;
  textAnswer?: string;
  pointsAwarded?: number;
  correct?: boolean;
  explanation?: string;
}

export interface QuizAttempt {
  id: number;
  quizId: number;
  quizTitle: string;
  /** FIX: pass threshold needed by ScoreBar — now sent from backend mapper. */
  passScorePercent: number;
  userId: number;
  userName: string;
  status: AttemptStatus;
  attemptNumber: number;
  startedAt?: string;
  submittedAt?: string;
  deadlineAt?: string;
  rawScore?: number;
  maxScore?: number;
  scorePercent?: number;
  passed?: boolean;
  resultHash?: string;
  hashValid?: boolean;
  identityConfirmed: boolean;
  /** FIX: name submitted during identity confirmation — now sent from backend mapper. */
  identityNameGiven?: string;
  hasIncident: boolean;
  incidentCount: number;
  reviewNotes?: string;
  reviewedBy?: string;
  invalidatedAt?: string;
  invalidatedBy?: string;
  invalidationReason?: string;
  questions?: DeliveredQuestion[]; // present only when IN_PROGRESS
  answers?: AttemptAnswerResult[]; // present only after grading
}

export interface AnswerSubmission {
  questionId: number;
  selectedOptionIds?: string;
  textAnswer?: string;
}

export interface SubmitAttemptRequest {
  answers: AnswerSubmission[];
}

export interface IdentityConfirmRequest {
  fullName: string;
  declaration: string;
}

export interface InvalidateAttemptRequest {
  reason: string;
}

// ── Incidents ─────────────────────────────────────────────────────────────────
export interface ProctoringIncident {
  id: number;
  attemptId: number;
  userId: number;
  userName: string;
  quizTitle: string;
  incidentType: IncidentType;
  description: string;
  occurredAt: string;
  autoDetected: boolean;
  resolved: boolean;
  resolvedAt?: string;
  resolvedBy?: string;
  resolutionNotes?: string;
  severity: string;
}

export interface FlagIncidentRequest {
  attemptId: number;
  incidentType: IncidentType;
  description: string;
  severity: string;
}

export interface ResolveIncidentRequest {
  resolutionNotes: string;
}

// ── Summary ───────────────────────────────────────────────────────────────────
export interface AssessmentSummary {
  totalQuizzes: number;
  totalAttempts: number;
  gradedAttempts: number;
  flaggedAttempts: number;
  invalidatedAttempts: number;
  openIncidents: number;
  avgScorePercent: number;
  avgPassRate: number;
}

// ── Questions ───────────────────────────────────────────────────────────────
export interface AnswerOption {
  id: number;
  optionText: string;
  correct: boolean;
  displayOrder: number;
}

export interface DeliveredOption {
  id: number;
  optionText: string;
  displayOrder: number;
}

export interface DeliveredQuestion {
  id: number;
  questionType: QuestionType;
  stem: string;
  points: number;
  options: DeliveredOption[];
}

export interface Question {
  id: number;
  quizId: number;
  questionType: QuestionType;
  stem: string;
  bankTag?: string;
  points: number;
  explanation?: string;
  active: boolean;
  options: AnswerOption[];
}

export interface CreateAnswerOptionRequest {
  optionText: string;
  correct: boolean;
  displayOrder: number;
}

export interface CreateQuestionRequest {
  questionType: QuestionType;
  stem: string;
  bankTag?: string;
  points: number;
  explanation?: string;
  options: CreateAnswerOptionRequest[];
}

// ── Attempts ─────────────────────────────────────────────────────────────────
export interface AttemptAnswerResult {
  questionId: number;
  questionStem: string;
  selectedOptionIds?: string;
  textAnswer?: string;
  pointsAwarded?: number;
  correct?: boolean;
  explanation?: string;
}

export interface QuizAttempt {
  id: number;
  quizId: number;
  quizTitle: string;
  userId: number;
  userName: string;
  status: AttemptStatus;
  attemptNumber: number;
  startedAt?: string;
  submittedAt?: string;
  deadlineAt?: string;
  rawScore?: number;
  maxScore?: number;
  scorePercent?: number;
  passed?: boolean;
  resultHash?: string;
  hashValid?: boolean;
  identityConfirmed: boolean;
  hasIncident: boolean;
  incidentCount: number;
  reviewNotes?: string;
  reviewedBy?: string;
  invalidatedAt?: string;
  invalidatedBy?: string;
  invalidationReason?: string;
  questions?: DeliveredQuestion[]; // present only when IN_PROGRESS
  answers?: AttemptAnswerResult[]; // present only after grading
}

export interface AnswerSubmission {
  questionId: number;
  selectedOptionIds?: string;
  textAnswer?: string;
}

export interface SubmitAttemptRequest {
  answers: AnswerSubmission[];
}

export interface IdentityConfirmRequest {
  fullName: string;
  declaration: string;
}

export interface InvalidateAttemptRequest {
  reason: string;
}

// ── Incidents ─────────────────────────────────────────────────────────────────
export interface ProctoringIncident {
  id: number;
  attemptId: number;
  userId: number;
  userName: string;
  quizTitle: string;
  incidentType: IncidentType;
  description: string;
  occurredAt: string;
  autoDetected: boolean;
  resolved: boolean;
  resolvedAt?: string;
  resolvedBy?: string;
  resolutionNotes?: string;
  severity: string;
}

export interface FlagIncidentRequest {
  attemptId: number;
  incidentType: IncidentType;
  description: string;
  severity: string;
}

export interface ResolveIncidentRequest {
  resolutionNotes: string;
}

// ── Summary ───────────────────────────────────────────────────────────────────
export interface AssessmentSummary {
  totalQuizzes: number;
  totalAttempts: number;
  gradedAttempts: number;
  flaggedAttempts: number;
  invalidatedAttempts: number;
  openIncidents: number;
  avgScorePercent: number;
  avgPassRate: number;
}

//═══════════════════════════════════════════════════════════════════════════
// US10 — Team Skills Dashboard types
// Append these to your existing src/types/index.ts
// ═══════════════════════════════════════════════════════════════════════════

export interface TeamFilter {
  location?: string;
  project?: string;
  tenureBand?: string;
}

export interface FilterOptions {
  locations: string[];
  projects: string[];
  tenureBands: string[];
}

export interface HeatmapMemberHeader {
  userId: number;
  fullName: string;
  jobTitle?: string;
  location?: string;
  orgUnit?: string;
  tenureMonths: number;
}

export interface SkillHeatmapRow {
  skillId: number;
  skillName: string;
  skillCategory?: string;
  /** One entry per member — null = skill not acquired */
  proficiencies: (ProficiencyLevel | null)[];
  requiredLevel?: ProficiencyLevel;
  metCount: number;
  missingCount: number;
  belowRequiredCount: number;
}

export interface MemberSkillSummary {
  userId: number;
  fullName: string;
  jobTitle?: string;
  location?: string;
  orgUnit?: string;
  tenureMonths: number;
  totalSkills: number;
  requiredSkillsMet: number;
  requiredSkillsMissing: number;
  skillReadinessPercent: number;
  completedCourses: number;
  activeCertifications: number;
  topGaps: string[];
}

export interface SuggestedCourse {
  courseId: number;
  courseTitle: string;
  category?: string;
  modality?: string;
  durationHours: number;
  rating: number;
  reason: string;
}

export interface GapCluster {
  skillId: number;
  skillName: string;
  skillCategory?: string;
  affectedMemberCount: number;
  affectedMembers: string[];
  severity: "HIGH" | "MEDIUM" | "LOW";
  suggestedCourses: SuggestedCourse[];
}

export interface TeamSkillsDashboard {
  appliedFilters: TeamFilter;
  teamSize: number;
  overallSkillReadinessPercent: number;
  totalSkillGaps: number;
  membersWithCriticalGaps: number;
  memberHeaders: HeatmapMemberHeader[];
  heatmapRows: SkillHeatmapRow[];
  memberSummaries: MemberSkillSummary[];
  gapClusters: GapCluster[];
}

// ═══════════════════════════════════════════════════════════════════════════
// US13 — KPI Trends & Scheduled Reports
// APPEND this block to the bottom of your src/types/index.ts
// ═══════════════════════════════════════════════════════════════════════════

export interface TimeSeriesPoint {
  period: string; // "2025-01"
  label: string; // "Jan 2025"
  actual: number;
  target: number;
  variance: number; // actual - target
  variancePct: number; // (actual-target)/target * 100
}

export interface KpiTrend {
  year: number;
  enrollments: TimeSeriesPoint[];
  completions: TimeSeriesPoint[];
  certifications: TimeSeriesPoint[];
  monthlySpend: TimeSeriesPoint[];

  completionRateByDept: Record<string, number>;
  enrollmentsByCategory: Record<string, number>;
  completionRateByRole: Record<string, number>;

  yearTotalEnrollments: number;
  yearTotalCompletions: number;
  yearTotalCertifications: number;
  yearTotalSpend: number;
  avgCompletionRate: number;
}

export interface ScheduledReportConfig {
  id: number;
  recipientEmail: string;
  recipientName?: string;
  schedule: "WEEKLY" | "MONTHLY";
  active: boolean;
  createdBy?: string;
  lastSentAt?: string;
  nextSendAt?: string;
}
