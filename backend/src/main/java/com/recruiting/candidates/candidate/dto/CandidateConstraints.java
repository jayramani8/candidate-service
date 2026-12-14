package com.recruiting.candidates.candidate.dto;

/** Validation limits shared by request DTOs; they mirror the column sizes in the database schema. */
public final class CandidateConstraints {

    public static final int NAME_MAX = 100;
    public static final int EMAIL_MAX = 254;
    public static final int PHONE_MAX = 20;
    public static final int TITLE_MAX = 150;
    public static final int COMPANY_MAX = 150;
    public static final int LOCATION_MAX = 100;
    public static final int SKILL_MAX = 50;
    public static final int SKILLS_PER_CANDIDATE_MAX = 30;
    public static final int EXPERIENCE_MAX = 60;

    /** Requires a dot in the domain part; the default {@code @Email} rule would accept {@code user@localhost}. */
    public static final String EMAIL_PATTERN = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";

    /** Digits with optional leading '+', allowing spaces, dashes and brackets as separators. */
    public static final String PHONE_PATTERN = "^\\+?[0-9][0-9 ()-]{5,18}[0-9]$";
    public static final String PHONE_MESSAGE = "must be a valid phone number, e.g. +91 98765 43210";

    private CandidateConstraints() {
    }
}
