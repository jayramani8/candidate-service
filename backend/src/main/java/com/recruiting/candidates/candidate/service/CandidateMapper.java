package com.recruiting.candidates.candidate.service;

import com.recruiting.candidates.candidate.domain.Candidate;
import com.recruiting.candidates.candidate.domain.CandidateStatus;
import com.recruiting.candidates.candidate.dto.CandidateResponse;
import com.recruiting.candidates.candidate.dto.CandidateWriteRequest;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Converts between API payloads and the entity, and owns input normalisation so the same rules apply
 * to stored data and to search terms (e.g. a skill stored from " Spring  Boot " is found by "spring boot").
 */
public final class CandidateMapper {

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private CandidateMapper() {
    }

    /** Copies a validated request onto the entity. Optional fields that are blank are stored as {@code null}. */
    public static void apply(CandidateWriteRequest request, Candidate candidate) {
        candidate.setFirstName(request.firstName().strip());
        candidate.setLastName(request.lastName().strip());
        candidate.setEmail(normalizeEmail(request.email()));
        candidate.setPhone(blankToNull(request.phone()));
        candidate.setCurrentTitle(blankToNull(request.currentTitle()));
        candidate.setCurrentCompany(blankToNull(request.currentCompany()));
        candidate.setLocation(blankToNull(request.location()));
        candidate.setYearsOfExperience(request.yearsOfExperience());
        candidate.setStatus(request.status() != null ? request.status() : CandidateStatus.NEW);
        candidate.replaceSkills(normalizeSkills(request.skills()));
    }

    public static CandidateResponse toResponse(Candidate candidate) {
        return new CandidateResponse(
                candidate.getId(),
                candidate.getVersion(),
                candidate.getFirstName(),
                candidate.getLastName(),
                candidate.getEmail(),
                candidate.getPhone(),
                candidate.getCurrentTitle(),
                candidate.getCurrentCompany(),
                candidate.getLocation(),
                candidate.getYearsOfExperience(),
                candidate.getStatus(),
                candidate.getSkills().stream().sorted().toList(),
                candidate.getCreatedAt(),
                candidate.getUpdatedAt());
    }

    public static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    /** Lower-cases, trims and collapses inner whitespace; blank entries are dropped and duplicates removed. */
    public static Set<String> normalizeSkills(Collection<String> skills) {
        Set<String> normalized = new LinkedHashSet<>();
        if (skills == null) {
            return normalized;
        }
        for (String skill : skills) {
            String value = normalizeText(skill);
            if (value != null) {
                normalized.add(value);
            }
        }
        return normalized;
    }

    /** Trimmed, single-spaced, lower-cased text, or {@code null} when nothing meaningful is left. */
    public static String normalizeText(String value) {
        String stripped = blankToNull(value);
        return stripped == null ? null : WHITESPACE.matcher(stripped).replaceAll(" ").toLowerCase(Locale.ROOT);
    }

    public static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped;
    }
}
